package com.eighteenChen.framework.security.interceptor;

import com.eighteenChen.LoginUser;
import com.eighteenChen.framework.common.exception.ForbiddenException;
import com.eighteenChen.framework.common.exception.ServiceException;
import com.eighteenChen.framework.common.exception.UnauthorizedException;
import com.eighteenChen.framework.common.response.Constants;
import com.eighteenChen.framework.security.annotation.PlatformAdminOnly;
import com.eighteenChen.framework.security.annotation.PublicApi;
import com.eighteenChen.framework.security.annotation.RequiresInternalService;
import com.eighteenChen.framework.security.context.InternalServiceRequestContext;
import com.eighteenChen.framework.security.context.SecurityUtils;
import com.eighteenChen.framework.security.menu.MenuPermissionVersionGuard;
import com.eighteenChen.framework.web.service.ApiSyncService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 业务接口访问守卫（鉴权前置）。
 *
 * <p>放在 HandlerInterceptor 而不是切面，是因为 Spring MVC 先做请求体绑定与
 * {@code @Valid} 参数校验、再调用被代理的 Controller 方法：切面的 {@code @Before}
 * 执行时机在参数校验之后，低权用户能拿到 400 的字段约束信息（信息泄露）。
 * 拦截器的 {@code preHandle} 早于参数解析，可以在任何校验之前就返回 401/403。</p>
 *
 * <p>本拦截器按以下顺序判定，命中即返回：</p>
 * <ol>
 *     <li>{@code @RequiresInternalService}：必须是可信服务调用</li>
 *     <li>{@code @PublicApi}：显式声明公开，直接放行</li>
 *     <li>{@code @PlatformAdminOnly}：必须是平台管理员</li>
 *     <li>接口文档路径：必须是平台管理员</li>
 *     <li>sys_api.perm_type：-1 停用/未登记 → 403，2 公开 → 放行，1 登录即可 → 校验登录</li>
 *     <li>perm_type = 0：比对 sys_menu_api 绑定的菜单与用户菜单</li>
 * </ol>
 *
 * <p>判定通过后写入请求属性 {@link #PERM_CHECKED_ATTRIBUTE}，
 * {@code PermissionAspect} 看到该标记会跳过重复判定（切面仍保留，用于兜底
 * 非 MVC 调用路径）。</p>
 */
@Slf4j
@Component
public class PlatformAccessInterceptor implements HandlerInterceptor {

    /** 已完成权限判定的请求属性名 */
    public static final String PERM_CHECKED_ATTRIBUTE = "miosen.security.permChecked";

    /** 只对业务 Controller 生效，框架端点（/error、actuator、springdoc）不受影响 */
    private static final String CONTROLLER_PACKAGE_PREFIX = "com.eighteenChen.controller";

    private static final String[] API_DOC_PATH_MARKERS = {"/v3/api-docs", "/swagger-ui", "/webjars/swagger-ui"};

    private final ApiSyncService apiSyncService;
    private final MenuPermissionVersionGuard menuPermissionVersionGuard;

    public PlatformAccessInterceptor(@Lazy ApiSyncService apiSyncService,
                                     @Lazy MenuPermissionVersionGuard menuPermissionVersionGuard) {
        this.apiSyncService = apiSyncService;
        this.menuPermissionVersionGuard = menuPermissionVersionGuard;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod handlerMethod) || !isBusinessController(handlerMethod)) {
            return true;
        }

        if (isInternalServiceOnly(handlerMethod)) {
            if (!InternalServiceRequestContext.isTrusted()) {
                log.warn("[PlatformAccess] 拒绝非可信内部调用: {} {}", request.getMethod(), request.getRequestURI());
                throw new ForbiddenException("内部接口仅允许可信服务调用");
            }
            return true;
        }

        // 代码里显式声明的公开接口优先，避免权限表配置缺失把登录/注册链路锁死
        if (isPublicApi(handlerMethod)) {
            return true;
        }

        if (isPlatformAdminOnly(handlerMethod)) {
            LoginUser user = SecurityUtils.getCheckUser();
            if (user == null) {
                throw new UnauthorizedException("未登录，请先登录");
            }
            if (!hasPlatformAdminRole(user)) {
                log.warn("[PlatformAccess] 非平台管理员访问平台功能: user={}, {} {}",
                        user.getUsername(), request.getMethod(), request.getRequestURI());
                throw new ForbiddenException("该功能仅平台管理员可操作");
            }
            request.setAttribute(PERM_CHECKED_ATTRIBUTE, Boolean.TRUE);
            return true;
        }

        String method = request.getMethod();
        String path = request.getRequestURI();

        if (isApiDocPath(path)) {
            LoginUser docUser = SecurityUtils.getCheckUser();
            if (docUser == null) {
                throw new UnauthorizedException("未登录，请先登录");
            }
            if (!hasPlatformAdminRole(docUser)) {
                throw new ForbiddenException("接口文档仅平台管理员可访问");
            }
            request.setAttribute(PERM_CHECKED_ATTRIBUTE, Boolean.TRUE);
            return true;
        }

        int permType;
        try {
            permType = apiSyncService.getPermType(method, path);
        } catch (Exception e) {
            log.error("查询接口权限策略失败: {} {}", method, path, e);
            throw new ServiceException(Constants.CODE_503, "接口权限数据不可用，请稍后重试");
        }

        // -1：接口未登记或已停用，直接拒绝，避免异常处理路径兜底成 500
        if (permType == -1) {
            throw new ForbiddenException("接口未登记或已停用");
        }

        // 2：公开接口，无需登录
        if (permType == 2) {
            request.setAttribute(PERM_CHECKED_ATTRIBUTE, Boolean.TRUE);
            return true;
        }

        LoginUser loginUser = SecurityUtils.getCheckUser();
        if (loginUser == null) {
            log.warn("[PlatformAccess] 未登录访问受保护接口: {} {}", method, path);
            throw new UnauthorizedException("未登录，请先登录");
        }

        // 1：登录即可
        if (permType == 1) {
            request.setAttribute(PERM_CHECKED_ATTRIBUTE, Boolean.TRUE);
            return true;
        }

        // 0：需要菜单权限
        menuPermissionVersionGuard.requireCurrent(loginUser);

        List<Long> requiredMenuIds;
        try {
            requiredMenuIds = apiSyncService.findMenuIdsByMethodAndPath(method, path);
        } catch (Exception e) {
            log.error("查询接口菜单权限失败: {} {}", method, path, e);
            throw new ServiceException(Constants.CODE_503, "接口权限数据不可用，请稍后重试");
        }
        if (requiredMenuIds == null || requiredMenuIds.isEmpty()) {
            throw new ForbiddenException("接口尚未配置菜单权限");
        }

        Set<Long> userMenuIds = collectMenuIds(loginUser.getMenus());
        if (userMenuIds.isEmpty()) {
            log.warn("[PlatformAccess] 用户无任何菜单权限: user={}, {} {}", loginUser.getUsername(), method, path);
            throw new ForbiddenException("没有操作权限");
        }
        if (requiredMenuIds.stream().noneMatch(userMenuIds::contains)) {
            log.warn("[PlatformAccess] 用户缺少接口关联菜单权限: user={}, {} {}, 需要菜单: {}",
                    loginUser.getUsername(), method, path, requiredMenuIds);
            throw new ForbiddenException("没有操作权限");
        }

        request.setAttribute(PERM_CHECKED_ATTRIBUTE, Boolean.TRUE);
        return true;
    }

    private boolean isBusinessController(HandlerMethod handlerMethod) {
        Class<?> beanType = handlerMethod.getBeanType();
        String packageName = beanType.getPackageName();
        return packageName != null && packageName.startsWith(CONTROLLER_PACKAGE_PREFIX);
    }

    private boolean isPlatformAdminOnly(HandlerMethod handlerMethod) {
        return handlerMethod.getMethod().isAnnotationPresent(PlatformAdminOnly.class)
                || handlerMethod.getBeanType().isAnnotationPresent(PlatformAdminOnly.class);
    }

    private boolean isInternalServiceOnly(HandlerMethod handlerMethod) {
        Class<?> beanType = handlerMethod.getBeanType();
        return handlerMethod.getMethod().isAnnotationPresent(RequiresInternalService.class)
                || beanType.isAnnotationPresent(RequiresInternalService.class)
                || (beanType.getSuperclass() != null
                    && beanType.getSuperclass().isAnnotationPresent(RequiresInternalService.class));
    }

    private boolean isPublicApi(HandlerMethod handlerMethod) {
        return handlerMethod.getMethod().isAnnotationPresent(PublicApi.class)
                || handlerMethod.getBeanType().isAnnotationPresent(PublicApi.class);
    }

    private boolean isApiDocPath(String path) {
        if (path == null) {
            return false;
        }
        for (String marker : API_DOC_PATH_MARKERS) {
            if (path.contains(marker)) {
                return true;
            }
        }
        return false;
    }

    private boolean hasPlatformAdminRole(LoginUser user) {
        if ("ROLE_ADMIN".equals(user.getRole())) {
            return true;
        }
        List<String> flags = user.getRoleFlags();
        return flags != null && flags.contains("ROLE_ADMIN");
    }

    private Set<Long> collectMenuIds(List<com.eighteenChen.UserEntity.Menu> menus) {
        Set<Long> menuIds = new HashSet<>();
        collectMenuIds(menus, menuIds);
        return menuIds;
    }

    private void collectMenuIds(List<com.eighteenChen.UserEntity.Menu> menus, Set<Long> menuIds) {
        if (menus == null) {
            return;
        }
        for (com.eighteenChen.UserEntity.Menu menu : menus) {
            if (menu == null || menu.getId() == null) {
                continue;
            }
            menuIds.add(menu.getId().longValue());
            collectMenuIds(menu.getChildren(), menuIds);
        }
    }
}
