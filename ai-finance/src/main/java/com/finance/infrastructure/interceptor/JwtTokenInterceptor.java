package com.finance.infrastructure.interceptor;

import com.finance.constant.ApplicationConstant;
import com.finance.infrastructure.properties.JwtProperties;
import com.finance.infrastructure.util.FinanceJwtUtil;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

@Slf4j
@Component
public class JwtTokenInterceptor implements HandlerInterceptor {

    @Autowired
    private JwtProperties jwtProperties;

    private static final String FORBIDDEN_BODY =
            "{\"code\":40300,\"message\":\"临时用户不能进行此项操作，请联系管理员开通权限\",\"data\":null}";

    /**
     * 临时用户可访问的只读 POST 接口
     */
    private static final java.util.List<String> READONLY_POST_PATHS = java.util.List.of(
            "/finance/v1/knowledge/pageQuery"
    );

    /**
     * 未知角色一律按最小权限（临时用户）处理
     */
    private boolean isCasual(String role) {
        return role == null || role.isBlank() || "casual".equalsIgnoreCase(role);
    }

    private boolean isWriteRequest(HttpServletRequest request) {
        String method = request.getMethod();
        if ("GET".equalsIgnoreCase(method) || "HEAD".equalsIgnoreCase(method) || "OPTIONS".equalsIgnoreCase(method)) {
            return false;
        }
        return !READONLY_POST_PATHS.contains(request.getRequestURI());
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        log.info("[ai-finance] 当前请求路径：{}", request.getRequestURI());
        if (!(handler instanceof HandlerMethod)) {
            return true;
        }
        String token = request.getHeader(jwtProperties.getTokenName());
        if (token != null && token.startsWith("Bearer ")) {
            token = token.substring(7);
        }
        try {
            if (token == null || token.isBlank()) {
                log.warn("[ai-finance] 无 JWT token");
                response.setStatus(401);
                return false;
            }
            Claims claims = FinanceJwtUtil.parseJWT(jwtProperties.getSecretKey(), token);
            String userName = claims.get(ApplicationConstant.USER_NAME, String.class);
            String role = claims.get(ApplicationConstant.ROLE, String.class);
            log.info("[ai-finance] 当前登陆用户：{}，角色：{}", userName, role);
            UserContextHolder.setCurrentUserName(userName);
            // 临时用户只读：拦截写操作，返回业务码供前端提示
            if (isCasual(role) && isWriteRequest(request)) {
                log.warn("[权限隔离] 临时用户[{}]尝试执行操作：{} {}", userName, request.getMethod(), request.getRequestURI());
                response.setStatus(HttpServletResponse.SC_OK);
                response.setCharacterEncoding("UTF-8");
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write(FORBIDDEN_BODY);
                return false;
            }
            return true;
        } catch (ExpiredJwtException ex) {
            log.warn("[ai-finance] JWT 过期");
            response.setStatus(401);
            UserContextHolder.removeCurrentUserName();
            return false;
        } catch (Exception ex) {
            log.warn("[ai-finance] JWT 解析失败：{}", ex.getMessage());
            response.setStatus(401);
            return false;
        }
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        UserContextHolder.removeCurrentUserName();
    }
}
