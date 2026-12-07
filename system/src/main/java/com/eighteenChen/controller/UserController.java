package com.eighteenChen.controller;


import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.poi.excel.ExcelReader;
import cn.hutool.poi.excel.ExcelUtil;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.eighteenChen.*;
import com.eighteenChen.framework.common.exception.*;
import com.eighteenChen.framework.common.redis.RedisUtils;
import com.eighteenChen.framework.common.redis.RedisKeys;
import com.eighteenChen.framework.common.response.Constants;
import com.eighteenChen.framework.common.response.Result;
import lombok.extern.slf4j.Slf4j;
import com.eighteenChen.framework.feign.client.AliyunCodeControllerClient;
import com.eighteenChen.UserEntity.User;
import com.eighteenChen.UserEntity.dto.UserProfileUpdateDTO;
import com.eighteenChen.UserEntity.dto.UserUpdateDTO;
import com.eighteenChen.UserEntity.vo.UserContactVO;
import com.eighteenChen.UserEntity.query.UserQueryVO;
import com.eighteenChen.framework.feign.client.EmailControllerClient;
import com.eighteenChen.framework.web.aspect.DeviceAspect;
import com.eighteenChen.framework.web.aspect.IpAspect;
import com.eighteenChen.framework.security.context.SecurityUtils;
import com.eighteenChen.framework.security.annotation.LoginRequired;
import com.eighteenChen.framework.security.annotation.PublicApi;

import com.eighteenChen.framework.security.annotation.RequiresInternalService;
import com.eighteenChen.framework.common.util.spring.TenantUtils;
import com.eighteenChen.framework.mybatis.config.TenantProperties;
import com.eighteenChen.Config.RegistrationProperties;
import com.eighteenChen.AuthEntity.dto.PasswordRegisterDTO;
import com.eighteenChen.service.PasswordRegistrationService;
import com.eighteenChen.service.PasswordCaptchaService;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletResponse;
import com.eighteenChen.framework.common.annotation.OperationLog;
import com.eighteenChen.ManagementEntity.ExportTask;
import com.eighteenChen.service.IExportTaskService;
import com.eighteenChen.service.IUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import jakarta.annotation.Resource;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.concurrent.TimeUnit;

/**
 * <p>
 *  前端控制器
 * </p>
 *
 Chart * @author
 * @since
 */
@Tag(name = "用户管理")
@RestController
@RequestMapping("/user")
@Slf4j
public class UserController {
    UserController(){
      log.info("用户模块加载");
    }

    @Resource
    IUserService userService;

    @Resource
    IExportTaskService exportTaskService;

    @Resource
    RedisUtils redisUtils;

    @Resource
    AliyunCodeControllerClient aliyunCodeControllerClient;

    @Resource
    EmailControllerClient emailControllerClient;

    @Resource
    TenantProperties tenantProperties;

    @Resource
    RegistrationProperties registrationProperties;

    @Resource
    PasswordRegistrationService passwordRegistrationService;

    @Resource
    PasswordCaptchaService passwordCaptchaService;

    @Operation(summary = "获取登录页系统配置")
    @GetMapping({"/login", "/login/config"})
    @PublicApi("登录页系统配置：登录前必须可读，仅返回功能开关，不含任何租户数据")
    public Result loginConfig() {
        LoginConfigVO config = new LoginConfigVO(
                tenantProperties.isEnabled(),
                registrationProperties.isEnabled(),
                registrationProperties.isSocialEnabled(),
                tenantProperties.isEnabled() && registrationProperties.isTenantSelfServiceEnabled(),
                tenantProperties.isEnabled() && registrationProperties.isInvitationEnabled(),
                registrationProperties.isRequireContactVerification(),
                registrationProperties.isRequireTenantApproval());
        config.setPasswordRegistrationEnabled(passwordRegistrationService.isAvailable());
        config.setPasswordCaptchaEnabled(passwordCaptchaService.isEnabled());
        return Result.success(config);
    }

    @Operation(summary = "获取登录注册图形验证码")
    @GetMapping("/captcha")
    @PublicApi("登录和注册前获取一次性图形验证码")
    public Result captcha(@RequestParam PasswordCaptchaService.Purpose purpose, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        return Result.success(passwordCaptchaService.issue(purpose, IpAspect.getIp()));
    }

    @Operation(summary = "普通账号注册")
    @PublicApi("公开注册：受注册策略、参数校验和来源限流控制，角色由服务端决定")
    @PostMapping("/register")
    public Result register(@RequestBody @Valid PasswordRegisterDTO request) {
        passwordCaptchaService.verify(PasswordCaptchaService.Purpose.REGISTER,
                request.getCaptchaId(), request.getCaptchaCode());
        return Result.success(passwordRegistrationService.register(request, IpAspect.getIp()));
    }

    /**
     * 用户登录接口
     */
    @Operation(summary = "用户登录")
    @OperationLog(title = "用户管理", businessType = "OTHER", saveParam = false, saveResult = false)
    @PostMapping("/login")
    public Result login(@RequestBody LoginUser loginUser) {
        try {
            // 获取设备信息
            String device = DeviceAspect.getDevice();
            String ip = IpAspect.getIp();

            log.info("管理员登录请求 - 用户名: {}, 设备: {}, IP: {}",
                    loginUser.getUsername(), device, ip);

            loginUser.setDevice(device);
            loginUser.setIp(ip);

            String username = loginUser.getUsername();
            String password = loginUser.getPassword();

            if (StrUtil.isBlank(username) || StrUtil.isBlank(password)) {
                log.warn("管理员登录参数错误 - 用户名: {}, 密码是否为空: {}",
                        username, StrUtil.isBlank(password));
                throw new ValidationException(Constants.CODE_700, "用户名和密码不能为空");
            }

            // 执行登录逻辑
            passwordCaptchaService.verify(PasswordCaptchaService.Purpose.LOGIN,
                    loginUser.getCaptchaId(), loginUser.getCaptchaCode());
            loginUser.setCaptchaId(null);
            loginUser.setCaptchaCode(null);
            LoginVO login = userService.login(loginUser);
//            Result loginResult = (Result) login
//
//            if (loginResult.getCode() == Constants.CODE_200) {
//                log.info("管理员登录成功 - 用户名: {}, 设备: {}, IP: {}",
//                        username, device, ip);
//            } else {
//                log.warn("管理员登录失败 - 用户名: {}, 原因: {}",
//                        username, loginResult.getMessage());
//            }

            return Result.success(login);
        } catch (UserException e) {
            // 处理用户验证异常（如新设备登录需要验证）
            log.warn("管理员登录需要验证 - 用户名: {}, 原因: {}",
                    loginUser.getUsername(), e.getMessage());
            return Result.error(e.getCode(), e.getMessage(), e.getData());
        } catch (ServiceException e) {
            // 处理业务异常，返回具体的错误信息
            log.warn("管理员登录失败 - 用户名: {}, 原因: {}",
                    loginUser.getUsername(), e.getMessage());
            return Result.error(e.getCode(), e.getMessage());
        } catch (ValidationException e) {
            log.warn("管理员登录校验失败 - 用户名: {}, 原因: {}",
                    loginUser.getUsername(), e.getMessage());
            return Result.error(e.getCode(), e.getMessage());
        } catch (RateLimitException e) {
            // 登录失败次数过多时返回 429，避免被当成 500
            log.warn("管理员登录被限流 - 用户名: {}, 原因: {}",
                    loginUser.getUsername(), e.getMessage());
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            // 处理其他未知异常
            log.error("管理员登录异常 - 用户名: {}, 错误: {}",
                    loginUser.getUsername(), e.getMessage(), e);
            return Result.error(Constants.CODE_500, "登录服务异常，请稍后重试");
        }
    }

    /**
     * 获取登录用户（从 Redis 加载登录时存储的完整信息，不含菜单）
     */
    @Operation(summary = "获取当前登录用户")
    @LoginRequired
    @GetMapping("getLoginUser")
    public Result getLoginUser(){
        LoginUser currentUser = SecurityUtils.getCheckUser();
        if (currentUser == null) {
            throw new UnauthorizedException(Constants.CODE_1005, "用户未登录");
        }
        // 从 Redis 加载登录时存储的完整 LoginUser
        LoginUser fullUser = userService.getLoginUserFromRedis(currentUser.getId());
        if (fullUser == null) {
            throw new UnauthorizedException(Constants.CODE_1005, "用户信息已过期，请重新登录");
        }
        fullUser.setMenus(null);  // menus 由 getUserMenus 提供
        return Result.success(fullUser);
    }

    /**
     * 获取当前用户的菜单和权限
     * @return 菜单和权限数据
     */
    @Operation(summary = "获取用户菜单和权限")
    @LoginRequired
    @GetMapping("getUserMenus")
    public Result getUserMenus(){
        return Result.success(userService.getUserMenus());
    }

    /**
     * 获取验证码
     * @param userIdentity 验证身份信息
     * @return 验证码发送结果
     */
    @Operation(summary = "获取验证码")
    @PostMapping("getCode")
    public Result getCode(@RequestBody UserForgotPass userIdentity){
        UserForgotPass user = JSONObject.parseObject(redisUtils.get(RedisKeys.userLoginValidate(IpAspect.getIp())), UserForgotPass.class);
        if(user == null){
            throw new UnauthorizedException(Constants.CODE_1005, "验证信息已过期，请重新登录");
        }
        if (Integer.valueOf(1).equals(userIdentity.getCodeType())) {
            return aliyunCodeControllerClient.SendingPhoneCode(user.getPhone());
        }
        if (Integer.valueOf(2).equals(userIdentity.getCodeType())) {
            return emailControllerClient.PathEmailNotice(user.getUsername(), user.getEmail());
        }
        throw new ValidationException(Constants.CODE_703, "不支持的验证码类型");
    }


    /**
     * 更新用户
     * @param request 用户更新信息
     * @return 更新结果
     */
    @Operation(summary = "更新用户信息")
    @OperationLog(title = "用户管理", businessType = "UPDATE", saveParam = false)
    @PostMapping
    public Result updateById(@RequestBody UserUpdateDTO request) {
        return Result.success(userService.saveManagedUser(request));
    }

    /**
     * 本人更新个人资料（个人中心 / 第三方登录引导页）。
     * 只允许修改昵称、联系方式、头像等非权限字段，角色/部门/租户只能走管理入口。
     */
    @Operation(summary = "更新本人资料")
    @OperationLog(title = "个人中心", businessType = "UPDATE")
    @LoginRequired
    @PostMapping("/profile")
    public Result updateProfile(@RequestBody UserProfileUpdateDTO request) {
        return Result.success(userService.updateSelfProfile(request));
    }
    /**
     * 修改密码
     * @param userPasswordDTO 用户密码信息
     * @return 修改结果
     */
    @Operation(summary = "修改本人密码")
    @OperationLog(title = "用户管理", businessType = "UPDATE", saveParam = false)
    @LoginRequired
    @PostMapping("/password")
    public Result password(@RequestBody UserPasswordDTO userPasswordDTO) {
        if (userPasswordDTO == null) {
            throw new ValidationException(Constants.CODE_700, "密码参数不能为空");
        }
        if (userPasswordDTO.getId() != null) {
            throw new ValidationException(Constants.CODE_700, "本人修改密码不能指定用户ID");
        }
        userService.updatePassword(userPasswordDTO);
        return Result.success();
    }

    /**
     * 管理员重置用户密码使用独立接口，使其可以在接口管理中只绑定“重置密码”按钮。
     * 不能再由同一个请求体中的 id 决定是否绕过本人密码接口的权限策略。
     */
    @Operation(summary = "重置用户密码")
    @OperationLog(title = "用户管理", businessType = "UPDATE", saveParam = false)
    @PostMapping("/{id}/reset-password")
    public Result resetPassword(@PathVariable Long id, @RequestBody UserPasswordDTO userPasswordDTO) {
        if (userPasswordDTO == null) {
            throw new ValidationException(Constants.CODE_700, "密码参数不能为空");
        }
        String newPassword = StrUtil.isNotBlank(userPasswordDTO.getNewPassword())
                ? userPasswordDTO.getNewPassword() : userPasswordDTO.getPassword();
        userService.resetPassword(id, newPassword);
        return Result.success();
    }

    /**
     * 根据id删除
     * @param id 用户 ID
     * @return 删除结果
     */
    @Operation(summary = "删除用户")
    @OperationLog(title = "用户管理", businessType = "DELETE")
    @DeleteMapping("/{id}")
    public Result delete(@PathVariable Integer id) {
        assertRemovable(List.of(id));
        return Result.success(userService.removeById(id));
    }

    /**
     * 批量删除
     * @param ids 用户 ID 列表
     * @return 批量删除结果
     */
    @Operation(summary = "批量删除用户")
    @OperationLog(title = "用户管理", businessType = "DELETE")
    @PostMapping("/del/batch")
    public Result deleteBatch(@RequestBody List<Integer> ids) {
        assertRemovable(ids);
        return Result.success(userService.removeByIds(ids));
    }
    /**
     * 删除前置校验：禁止删除当前登录用户、禁止删除超级管理员，并且只能操作当前数据范围内的用户。
     */
    private void assertRemovable(List<Integer> ids) {
        if (CollUtil.isEmpty(ids)) {
            throw new ValidationException(Constants.CODE_700, "请选择要删除的用户");
        }
        LoginUser operator = SecurityUtils.getCheckUser();
        Long operatorId = operator == null ? null : operator.getId();
        for (Integer id : ids) {
            if (id == null) {
                continue;
            }
            if (operatorId != null && operatorId.equals(id.longValue())) {
                throw new ForbiddenException("不能删除当前登录用户");
            }
            User target = userService.getAccessibleUser(id.longValue());
            if (target == null) {
                throw new ValidationException(Constants.CODE_602, "用户不存在或无权操作该用户");
            }
            if (containsAdminRoleFlag(target.getRole())) {
                throw new ForbiddenException("不能删除超级管理员账号");
            }
        }
    }

    private boolean containsAdminRoleFlag(String roleFlags) {
        if (StrUtil.isBlank(roleFlags)) {
            return false;
        }
        for (String flag : roleFlags.split(",")) {
            if ("ROLE_ADMIN".equalsIgnoreCase(flag.trim())) {
                return true;
            }
        }
        return false;
    }

    /**
     * 查询所有
     * @return 用户列表
     */
    @Operation(summary = "查询所有用户")
    @GetMapping
    public Result findAll() {
        return Result.success(userService.list().stream().map(User::withoutSecrets).collect(Collectors.toList()));
    }

    @Operation(summary = "根据角色查询用户")
    @GetMapping("/role/{role}")
    public Result findUsersByRole(@PathVariable String role) {
        LambdaQueryWrapper<User> queryWrapper = new LambdaQueryWrapper<User>()
                .eq(User::getRole, role);
        List<User> list = userService.list(queryWrapper).stream().map(User::withoutSecrets).collect(Collectors.toList());
        return Result.success(list);
    }

    @Operation(summary = "查询用户通知联系方式")
    @GetMapping("/internal/{id}/contact")
    @RequiresInternalService
    public Result<UserContactVO> findContact(@PathVariable Long id) {
        Long tenantId = tenantProperties.isEnabled() ? TenantUtils.requireTenantId() : null;
        User user = tenantId == null
                ? userService.getById(id)
                : TenantUtils.withTenantId(tenantId, () -> userService.getById(id));
        if (user == null) {
            return Result.success(null);
        }
        UserContactVO contact = new UserContactVO();
        contact.setId(user.getId());
        contact.setTenantId(user.getTenantId());
        contact.setUsername(user.getUsername());
        contact.setNickname(user.getNickname());
        contact.setEmail(user.getEmail());
        contact.setPhone(user.getPhone());
        return Result.success(contact);
    }

    @Operation(summary = "查询用户详情")
    @GetMapping("/{id}")
    public Result findOne(@PathVariable Integer id) {
        com.eighteenChen.UserEntity.dto.UserDTO user = userService.getAccessibleUserDetail(id.longValue());
        if (user == null) {
            throw new ValidationException(Constants.CODE_602, "用户不存在或无权访问");
        }
        return Result.success(user);
    }

    @Operation(summary = "根据用户名查询用户（不传 username 时返回当前登录用户）")
    @LoginRequired
    @GetMapping("/username")
    public Result findByUsername(@RequestParam(value = "username", required = false) String username) {
        String currentUsername = SecurityUtils.getUserName();
        String target = StrUtil.isBlank(username) ? currentUsername : username.trim();
        if (!target.equalsIgnoreCase(currentUsername) && !currentUserIsAdmin()) {
            // 非管理员只允许查自己，避免通过用户名枚举他人手机号/邮箱
            throw new ForbiddenException("无权查询其他用户信息");
        }
        LambdaQueryWrapper<User> queryWrapper = new LambdaQueryWrapper<User>()
                .eq(User::getUsername, target);
        User user = userService.getOne(queryWrapper);
        return Result.success(user == null ? null : user.withoutSecrets());
    }

    /** 当前登录人是否具备管理员角色（仅管理员可按用户名查询他人）。 */
    private boolean currentUserIsAdmin() {
        LoginUser current = SecurityUtils.getSysUser();
        if (current == null || CollUtil.isEmpty(current.getRoleFlags())) {
            return false;
        }
        return current.getRoleFlags().stream()
                .anyMatch(flag -> flag != null && containsAdminRoleFlag(flag.trim()));
    }

    @Operation(summary = "分页查询用户")
    @GetMapping("/page")
    public Result findPage(@jakarta.validation.Valid UserQueryVO query) {
        return Result.success(userService.findPage(query));
    }

    /**
     * 导出用户数据（异步任务模式）
     * 创建导出任务后立即返回任务ID，前端轮询进度，完成后下载
     */
    @Operation(summary = "导出用户数据")
    @OperationLog(title = "用户管理", businessType = "EXPORT")
    @PostMapping("/export")
    public Result export(@jakarta.validation.Valid @RequestBody(required = false) UserQueryVO query) {
        Long userId = SecurityUtils.getUserId();
        ExportTask task = exportTaskService.createAndExecute(
                "用户数据导出", "user", JSON.toJSONString(query == null ? new UserQueryVO() : query), userId);
        return Result.success(task);
    }

    /**
     * excel 导入
     * @param file 用户导入文件
     * @throws Exception 导入异常
     */
    @Operation(summary = "导入用户数据")
    @OperationLog(title = "用户管理", businessType = "IMPORT")
    @PostMapping("/import")
    public Result imp(@RequestParam("file") MultipartFile file,
                      @RequestParam(value = "tenantId", required = false) Long tenantId) throws Exception {
        if (file == null || file.isEmpty()) {
            throw new ValidationException(Constants.CODE_700, "请选择要导入的用户文件");
        }
        String fileName = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);
        try (InputStream inputStream = file.getInputStream()) {
            List<Map<String, Object>> rows;
            if (fileName.endsWith(".csv")) {
                rows = readCsvRows(inputStream);
            } else {
                try {
                    ExcelReader reader = ExcelUtil.getReader(inputStream);
                    rows = reader.readAll();
                } catch (RuntimeException exception) {
                    // 用户选了非 Excel 文件时给出可读提示，避免 500 系统内部错误。
                    throw new ValidationException(Constants.CODE_1101,
                            "文件格式不支持，请上传 Excel（.xlsx/.xls）或 CSV 文件");
                }
            }
            // 表头统一按「名称 -> 字段」映射解析：不同来源的模板可能写「用户名 / 用户账号 /
            // 账号 / username」，还可能带星号或空格，逐行显式映射比依赖实体注解更能容错。
            List<User> users = toImportUsers(rows);
            if (users.isEmpty()) {
                throw new ValidationException(Constants.CODE_700,
                        "导入文件中没有用户数据，请确认首行是表头（需包含「用户名」列），数据从第二行开始");
            }
            int imported = userService.createImportedUsers(users, tenantId);
            return Result.success(imported);
        }
    }

    /** 解析 CSV：首行表头，兼容 UTF-8 BOM、逗号分隔与双引号包裹。 */
    private List<Map<String, Object>> readCsvRows(InputStream inputStream) throws IOException {
        String text = new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
        if (text.startsWith("\uFEFF")) {
            text = text.substring(1);
        }
        List<Map<String, Object>> rows = new ArrayList<>();
        String[] lines = text.split("\r?\n");
        if (lines.length == 0) {
            return rows;
        }
        List<String> headers = splitCsvLine(lines[0]);
        for (int i = 1; i < lines.length; i++) {
            if (StrUtil.isBlank(lines[i])) {
                continue;
            }
            List<String> cells = splitCsvLine(lines[i]);
            Map<String, Object> row = new LinkedHashMap<>();
            for (int c = 0; c < headers.size(); c++) {
                row.put(headers.get(c), c < cells.size() ? cells.get(c) : null);
            }
            rows.add(row);
        }
        return rows;
    }

    private List<String> splitCsvLine(String line) {
        List<String> cells = new ArrayList<>();
        StringBuilder builder = new StringBuilder();
        boolean inQuote = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '"') {
                if (inQuote && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    builder.append('"');
                    i++;
                } else {
                    inQuote = !inQuote;
                }
            } else if (ch == ',' && !inQuote) {
                cells.add(builder.toString().trim());
                builder.setLength(0);
            } else {
                builder.append(ch);
            }
        }
        cells.add(builder.toString().trim());
        return cells;
    }

    /** Excel 表头别名到 User 字段的映射，解析时先归一化再匹配。 */
    private static final Map<String, String> USER_IMPORT_HEADERS = buildUserImportHeaders();

    private static Map<String, String> buildUserImportHeaders() {
        Map<String, String> headers = new HashMap<>();
        for (String name : new String[]{"用户名", "用户账号", "用户名称", "账号", "账户", "登录名", "登录账号", "username"}) {
            headers.put(name, "username");
        }
        for (String name : new String[]{"密码", "初始密码", "登录密码", "password"}) {
            headers.put(name, "password");
        }
        for (String name : new String[]{"昵称", "姓名", "用户昵称", "nickname"}) {
            headers.put(name, "nickname");
        }
        for (String name : new String[]{"邮箱", "电子邮箱", "email", "mail"}) {
            headers.put(name, "email");
        }
        for (String name : new String[]{"电话", "手机", "手机号", "联系电话", "phone", "mobile"}) {
            headers.put(name, "phone");
        }
        for (String name : new String[]{"地址", "联系地址", "address"}) {
            headers.put(name, "address");
        }
        for (String name : new String[]{"生日", "出生日期", "birthday"}) {
            headers.put(name, "birthday");
        }
        for (String name : new String[]{"性别", "gender", "sex"}) {
            headers.put(name, "gender");
        }
        for (String name : new String[]{"角色", "角色标识", "role"}) {
            headers.put(name, "role");
        }
        for (String name : new String[]{"积分", "总积分", "points", "totalpoints"}) {
            headers.put(name, "totalPoints");
        }
        for (String name : new String[]{"是否激活", "是否注册", "状态", "isregister"}) {
            headers.put(name, "isRegister");
        }
        for (String name : new String[]{"头像", "头像地址", "avatarurl"}) {
            headers.put(name, "avatarUrl");
        }
        return headers;
    }

    /** 表头归一化：去掉空白（含全角空格）、星号和冒号，并统一小写。 */
    private static String normalizeHeader(String header) {
        if (header == null) {
            return "";
        }
        return header.replaceAll("[\\s\\p{Z}*:：]+", "").toLowerCase(Locale.ROOT);
    }

    private static String cellText(Object value) {
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).replaceAll("[\\s\\p{Z}]+", " ").trim();
        return text.isEmpty() ? null : text;
    }

    private static Boolean parseBoolean(String text) {
        if (text == null) {
            return null;
        }
        String normalized = text.trim().toLowerCase(Locale.ROOT);
        if (normalized.isEmpty()) {
            return null;
        }
        return switch (normalized) {
            case "1", "true", "y", "yes", "是", "启用", "激活", "已激活", "已注册" -> Boolean.TRUE;
            case "0", "false", "n", "no", "否", "禁用", "未激活", "未注册" -> Boolean.FALSE;
            default -> throw new ValidationException(Constants.CODE_700, "「是否激活」列只能填写 是/否：" + text);
        };
    }

    private List<User> toImportUsers(List<Map<String, Object>> rows) {
        List<User> users = new ArrayList<>();
        if (CollUtil.isEmpty(rows)) {
            return users;
        }
        for (Map<String, Object> row : rows) {
            if (row == null || row.isEmpty()) {
                continue;
            }
            Map<String, String> values = new HashMap<>();
            for (Map.Entry<String, Object> cell : row.entrySet()) {
                String field = USER_IMPORT_HEADERS.get(normalizeHeader(cell.getKey()));
                if (field == null) {
                    continue;
                }
                String text = cellText(cell.getValue());
                if (text != null) {
                    values.put(field, text);
                }
            }
            if (values.isEmpty()) {
                continue;
            }
            User user = new User();
            user.setUsername(values.get("username"));
            user.setPassword(values.get("password"));
            user.setNickname(values.get("nickname"));
            user.setEmail(values.get("email"));
            user.setPhone(values.get("phone"));
            user.setAddress(values.get("address"));
            user.setBirthday(values.get("birthday"));
            user.setGender(values.get("gender"));
            user.setRole(values.get("role"));
            user.setAvatarUrl(values.get("avatarUrl"));
            user.setIsRegister(parseBoolean(values.get("isRegister")));
            String points = values.get("totalPoints");
            if (StrUtil.isNotBlank(points)) {
                try {
                    user.setTotalPoints(Double.parseDouble(points.trim()));
                } catch (NumberFormatException exception) {
                    throw new ValidationException(Constants.CODE_700, "「积分」列必须是数字：" + points);
                }
            }
            users.add(user);
        }
        return users;
    }

}
