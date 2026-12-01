package com.eighteenChen.framework.security.aspect;

import com.eighteenChen.LoginUser;
import com.eighteenChen.framework.common.exception.ForbiddenException;
import com.eighteenChen.framework.common.exception.ServiceException;
import com.eighteenChen.framework.common.response.Constants;
import com.eighteenChen.framework.security.annotation.RequiresInternalService;
import com.eighteenChen.framework.security.annotation.PlatformAdminOnly;
import com.eighteenChen.framework.security.context.InternalServiceRequestContext;
import com.eighteenChen.framework.common.exception.UnauthorizedException;
import com.eighteenChen.framework.security.context.SecurityUtils;
import com.eighteenChen.framework.security.interceptor.PlatformAccessInterceptor;
import com.eighteenChen.framework.security.menu.MenuPermissionVersionGuard;
import com.eighteenChen.framework.web.service.ApiSyncService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 动态权限校验切面
 * 拦截所有Controller方法，根据请求路径+方法查表判断权限
 */
@Aspect
@Component
@Order(1)
@Slf4j
public class PermissionAspect {

    @Autowired
    private ApiSyncService apiSyncService;

    @Autowired
    private MenuPermissionVersionGuard menuPermissionVersionGuard;

    @Before("com.eighteenChen.framework.web.aspect.commonAspect.commonPointcut()")
    public void doBefore(JoinPoint joinPoint) {
        // 获取当前请求的HTTP方法和路径
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            return;
        }
        HttpServletRequest request = attributes.getRequest();
        // PlatformAccessInterceptor 已经在参数绑定之前完成同一套判定（含平台管理员、
        // 接口策略、菜单权限），这里直接跳过，避免重复查询 Redis/数据库。
        if (Boolean.TRUE.equals(request.getAttribute(PlatformAccessInterceptor.PERM_CHECKED_ATTRIBUTE))) {
            return;
        }
        String method = request.getMethod();
        String path = request.getRequestURI();

        // Internal controllers are reachable only through a verified service signature.
        // Their caller allow-list is enforced by the controller, and they must not be
        // blocked by end-user menu permissions forwarded with a Feign request.
        if (isInternalOnly(joinPoint)) {
            if (!InternalServiceRequestContext.isTrusted()) {
                throw new ForbiddenException("内部接口仅允许可信服务调用");
            }
            return;
        }

        // 标记为平台专有的能力只允许平台管理员操作。
        // 该判定与 sys_api.perm_type、角色菜单授权解耦：即便误授了平台菜单，
        // 租户管理员也不能越权读写平台维护的数据。
        if (isPlatformAdminOnly(joinPoint)) {
            LoginUser platformUser = SecurityUtils.getCheckUser();
            if (platformUser == null) {
                throw new UnauthorizedException("未登录，请先登录");
            }
            if (!hasPlatformAdminRole(platformUser)) {
                throw new ForbiddenException("该功能仅平台管理员可操作");
            }
            return;
        }

        // 接口文档（OpenAPI / Swagger）会暴露全量接口契约与内部数据结构，
        // 只允许平台管理员访问。这里不依赖 sys_api.perm_type 与菜单绑定：
        // 新环境首次同步后菜单绑定可能尚未建立，若走菜单校验管理员也会拿到 403。
        if (isApiDocPath(path)) {
            LoginUser docUser = SecurityUtils.getCheckUser();
            if (docUser == null) {
                throw new UnauthorizedException("未登录，请先登录");
            }
            if (!hasPlatformAdminRole(docUser)) {
                throw new ForbiddenException("接口文档仅平台管理员可访问");
            }
            return;
        }
        // 查询接口权限类型
        int permType;
        try {
            permType = apiSyncService.getPermType(method, path);
        } catch (Exception e) {
            log.error("查询接口权限类型失败: {} {}", method, path, e);
            throw new ServiceException(Constants.CODE_503, "接口权限服务暂不可用，请稍后重试");
        }

        // 过滤器应已拦截未登记接口；切面再次拒绝，避免直连或过滤器异常导致放行。
        if (permType == -1) {
            throw new ForbiddenException("接口未登记或已停用");
        }

        // 不登录开放：直接放行
        if (permType == 2) {
            return;
        }

        // 以下需要登录
        LoginUser loginUser = SecurityUtils.getCheckUser();
        if (loginUser == null) {
            log.warn("[PermissionAspect] 用户未登录, getCheckUser()=null");
            throw new UnauthorizedException("未登录，请先登录");
        }

        // 登录后开放：已登录即可，不需要权限校验
        if (permType == 1) {
            return;
        }

        // permType == 0：需要认证（权限校验）
        // 菜单变更后不能继续使用 Redis 中的旧菜单树完成授权。
        menuPermissionVersionGuard.requireCurrent(loginUser);
        List<Long> requiredMenuIds;
        try {
            requiredMenuIds = apiSyncService.findMenuIdsByMethodAndPath(method, path);
        } catch (Exception e) {
            log.error("查询接口权限失败: {} {}", method, path, e);
            throw new ServiceException(Constants.CODE_503, "接口权限服务暂不可用，请稍后重试");
        }

        if (requiredMenuIds == null || requiredMenuIds.isEmpty()) {
            throw new ForbiddenException("接口尚未配置菜单权限");
        }

        Set<Long> userMenuIds = collectMenuIds(loginUser.getMenus());
        if (userMenuIds.isEmpty()) {
            log.warn("用户 {} 无任何权限，访问: {} {}", loginUser.getUsername(), method, path);
            throw new ForbiddenException("没有操作权限");
        }

        boolean hasPermission = requiredMenuIds.stream().anyMatch(userMenuIds::contains);
        if (!hasPermission) {
            log.warn("用户 {} 缺少接口关联菜单权限: {} {}, 需要菜单: {}",
                    loginUser.getUsername(), method, path, requiredMenuIds);
            throw new ForbiddenException("没有操作权限");
        }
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

    /** 接口文档路径标记：命中即视为 OpenAPI / Swagger 文档端点 */
    private static final String[] API_DOC_PATH_MARKERS = {"/v3/api-docs", "/swagger-ui", "/webjars/swagger-ui"};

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

    private boolean hasPlatformAdminRole(LoginUser loginUser) {
        if ("ROLE_ADMIN".equals(loginUser.getRole())) {
            return true;
        }
        List<String> flags = loginUser.getRoleFlags();
        return flags != null && flags.contains("ROLE_ADMIN");
    }
    /** 平台级功能标记：方法或声明类上存在 {@link PlatformAdminOnly} 即为平台专属 */
    private boolean isPlatformAdminOnly(JoinPoint joinPoint) {
        if (!(joinPoint.getSignature() instanceof MethodSignature methodSignature)) {
            return false;
        }
        java.lang.reflect.Method method = methodSignature.getMethod();
        Class<?> declaringClass = method.getDeclaringClass();
        return method.isAnnotationPresent(PlatformAdminOnly.class)
                || declaringClass.isAnnotationPresent(PlatformAdminOnly.class);
    }

    private boolean isInternalOnly(JoinPoint joinPoint) {
        if (!(joinPoint.getSignature() instanceof MethodSignature methodSignature)) {
            return false;
        }
        java.lang.reflect.Method method = methodSignature.getMethod();
        Class<?> declaringClass = method.getDeclaringClass();
        return method.isAnnotationPresent(RequiresInternalService.class)
                || declaringClass.isAnnotationPresent(RequiresInternalService.class)
                || declaringClass.getSuperclass() != null
                && declaringClass.getSuperclass().isAnnotationPresent(RequiresInternalService.class);
    }
}
