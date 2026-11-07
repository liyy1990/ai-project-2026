package com.agent.infrastructure.interceptor;

import com.agent.common.constant.ApplicationConstant;
import com.agent.common.utils.JwtUtil;
import com.agent.pojo.properties.JwtProperties;
import com.ai.enums.UserRoleEnum;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * @Author LiYuanYuan
 * @Description jwt令牌校验的拦截器
 * @Version 1.0
 */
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
            "/agent/v1/recruitment/status"
    );

    /**
     * 判断是否写操作（读接口中的POST查询在白名单放行）
     */
    private boolean isWriteRequest(HttpServletRequest request) {
        String method = request.getMethod();
        if ("GET".equalsIgnoreCase(method) || "HEAD".equalsIgnoreCase(method) || "OPTIONS".equalsIgnoreCase(method)) {
            return false;
        }
        return !READONLY_POST_PATHS.contains(request.getRequestURI());
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        log.info("当前请求路径：{}", request.getRequestURI());
        // 判断当前拦截到的是Controller的方法还是其他资源
        if (!(handler instanceof HandlerMethod)) {
            //不是Controller的方法,直接放行
            return true;
        }
        // 从请求头中获取令牌
        String token = request.getHeader(jwtProperties.getTokenName());
        // 校验令牌是否存在 且 是否以 "Bearer " 开头
        if (token != null && token.startsWith("Bearer ")) {
            token = token.substring(7);
        }

        // 校验令牌
        try {
            log.info("token:{}", token);
            Claims claims = JwtUtil.parseJWT(jwtProperties.getSecretKey(), token);
            String userName = claims.get(ApplicationConstant.USER_NAME).toString();
            Object role = claims.get(ApplicationConstant.ROLE);
            log.info("当前登陆用户：{}，角色：{}", userName, role);
            UserContextHolder.setCurrentUserName(userName);
            // 临时用户只读：拦截写操作，返回业务码供前端提示
            if (UserRoleEnum.isCasual(role == null ? null : role.toString()) && isWriteRequest(request)) {
                log.warn("[权限隔离] 临时用户[{}]尝试执行操作：{} {}", userName, request.getMethod(), request.getRequestURI());
                response.setStatus(HttpServletResponse.SC_OK);
                response.setCharacterEncoding("UTF-8");
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write(FORBIDDEN_BODY);
                return false;
            }
            //3、通过，放行
            return true;
        }
        catch (ExpiredJwtException ex) {
            response.setStatus(401);
            UserContextHolder.removeCurrentUserName();
            return false;
        } catch (Exception ex) {
            // 不通过，响应401状态码
            response.setStatus(401);
            UserContextHolder.removeCurrentUserName();
            return false;
        }
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        UserContextHolder.removeCurrentUserName();
    }

}
