package com.agent.infrastructure.interceptor;

public class UserContextHolder {

    public static ThreadLocal<String> threadLocal = new ThreadLocal<>();

    public static void setCurrentUserName(String userName) {
        threadLocal.set(userName);
    }

    public static String getCurrentUserName() {
        return threadLocal.get();
    }

    public static void removeCurrentUserName() {
        threadLocal.remove();
    }

}
