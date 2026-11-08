package com.ai.aspect.interceptor.jwt;

import com.ai.aspect.interceptor.JwtTokenInterceptor;
import com.ai.aspect.interceptor.RolePermissionInterceptor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * @Author LiYuanYuan
 * @Description: 注册JWT拦截器 + ChatClient Bean
 * @Version 1.0
 */
@Configuration
public class ApplicationConfig implements WebMvcConfigurer {

    @Autowired
    private JwtTokenInterceptor jwtTokenInterceptor;

    @Autowired
    private RolePermissionInterceptor rolePermissionInterceptor;


    @Bean
    public ChatClient chatClient(ChatClient.Builder builder) {
        return builder.build();
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {

        registry.addInterceptor(jwtTokenInterceptor)
                // 拦截所有接口
                .addPathPatterns("/api/v1/**")
                // 排除登录注册接口
                .excludePathPatterns(
                        "/api/v1/user/login",
                        "/api/v1/user/register",
                        "/api/v1/hotWord/accumulate",
                        "/api/v1/hotWord/getList",
                        "/v3/api-docs/**",
                        "/swagger-ui/**",
                        "/swagger-ui.html"
                );

        // 角色权限拦截：需在JWT拦截器之后执行（依赖BaseContext中的角色）
        registry.addInterceptor(rolePermissionInterceptor)
                .addPathPatterns("/api/v1/**")
                .excludePathPatterns(
                        "/api/v1/user/login",
                        "/api/v1/user/register",
                        "/api/v1/hotWord/accumulate",
                        "/api/v1/hotWord/getList",
                        "/v3/api-docs/**",
                        "/swagger-ui/**",
                        "/swagger-ui.html"
                );
    }
}
