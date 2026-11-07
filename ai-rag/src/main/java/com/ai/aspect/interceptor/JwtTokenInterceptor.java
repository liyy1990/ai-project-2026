package com.ai.aspect.interceptor;

import com.ai.aspect.interceptor.jwt.BaseContext;
import com.ai.aspect.interceptor.jwt.JwtProperties;
import com.ai.constant.ApplicationConstant;
import com.ai.utils.JwtUtil;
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
            BaseContext.setCurrentUserName(userName);
            BaseContext.setCurrentRole(role == null ? null : role.toString());
            //3、通过，放行
            return true;
        }
        catch (ExpiredJwtException ex) {
            response.setStatus(401);
            BaseContext.removeCurrentUserName();
            BaseContext.removeCurrentRole();
            return false;
        }
        catch (Exception ex) {
            // 不通过，响应401状态码
            response.setStatus(401);
            BaseContext.removeCurrentUserName();
            BaseContext.removeCurrentRole();
            return false;
        }
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        // 清理线程变量，避免线程复用导致的用户/角色串号
        BaseContext.removeCurrentUserName();
        BaseContext.removeCurrentRole();
    }


}
