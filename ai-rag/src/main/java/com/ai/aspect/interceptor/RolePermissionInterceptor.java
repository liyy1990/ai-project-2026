package com.ai.aspect.interceptor;

import com.ai.aspect.interceptor.jwt.BaseContext;
import com.ai.enums.UserRoleEnum;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.List;

/**
 * 角色权限拦截器：临时用户（casual）只能查看，不能执行任何写操作。
 * 读接口中部分使用 POST 的查询接口在白名单中放行。
 */
@Slf4j
@Component
public class RolePermissionInterceptor implements HandlerInterceptor {

    /**
     * 临时用户可访问的只读 POST 接口（查询/下载/退出/修改本人密码）
     */
    private static final List<String> READONLY_POST_PATHS = List.of(
            "/api/v1/user/pageList",
            "/api/v1/user/logout",
            "/api/v1/user/updatePassword",
            "/api/v1/operateLog/pageList",
            "/api/v1/knowledge/pageQuery",
            "/api/v1/knowledge/download",
            "/api/v1/sensitiveWords/pageQuery",
            "/api/v1/aiRag/ragTopics",
            "/api/v1/aiRag/getChatHistory"
    );

    private static final String FORBIDDEN_BODY =
            "{\"code\":40300,\"message\":\"临时用户不能进行此项操作，请联系管理员开通权限\",\"data\":null}";

    /**
     * 使用 GET 但属于写操作的接口，临时用户同样禁止
     */
    private static final List<String> WRITE_GET_PATHS = List.of(
            "/api/v1/hotWord/clean"
    );

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if (!(handler instanceof HandlerMethod)) {
            return true;
        }
        // 仅限制临时用户，管理员/正式用户放行
        if (!UserRoleEnum.isCasual(BaseContext.getCurrentRole())) {
            return true;
        }
        String method = request.getMethod();
        boolean readMethod = "GET".equalsIgnoreCase(method)
                || "HEAD".equalsIgnoreCase(method)
                || "OPTIONS".equalsIgnoreCase(method);
        if (readMethod && !WRITE_GET_PATHS.contains(request.getRequestURI())) {
            return true;
        }
        String uri = request.getRequestURI();
        if (READONLY_POST_PATHS.contains(uri)) {
            return true;
        }
        log.warn("[权限隔离] 临时用户[{}]尝试执行操作：{} {}", BaseContext.getCurrentUserName(), method, uri);
        // 统一返回 HTTP 200 + 业务码，便于前端统一弹出提示
        response.setStatus(HttpServletResponse.SC_OK);
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(FORBIDDEN_BODY);
        return false;
    }
}
