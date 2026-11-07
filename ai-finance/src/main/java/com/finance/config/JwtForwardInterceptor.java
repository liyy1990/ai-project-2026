package com.finance.config;

import com.finance.infrastructure.interceptor.UserContextHolder;
import okhttp3.Interceptor;
import okhttp3.Request;
import okhttp3.Response;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * OkHttp 调用下游时自动转发当前登录用户信息（X-Finance-User 头）
 */
@Component
public class JwtForwardInterceptor implements Interceptor {
    @Override
    public Response intercept(Chain chain) throws IOException {
        Request original = chain.request();
        Request.Builder builder = original.newBuilder();
        String user = UserContextHolder.getCurrentUserName();
        if (user != null && !user.isBlank()) {
            builder.header("X-Finance-User", user);
        }
        return chain.proceed(builder.build());
    }
}
