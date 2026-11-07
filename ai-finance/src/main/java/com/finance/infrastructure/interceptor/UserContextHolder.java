package com.finance.infrastructure.interceptor;

public class UserContextHolder {
    private static final ThreadLocal<String> HOLDER = new ThreadLocal<>();

    public static void setCurrentUserName(String userName) {
        HOLDER.set(userName);
    }

    public static String getCurrentUserName() {
        return HOLDER.get();
    }

    public static void removeCurrentUserName() {
        HOLDER.remove();
    }
}
