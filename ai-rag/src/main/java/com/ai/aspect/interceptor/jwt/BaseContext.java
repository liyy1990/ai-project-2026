package com.ai.aspect.interceptor.jwt;

public class BaseContext {

    public static ThreadLocal<String> threadLocal = new ThreadLocal<>();

    public static ThreadLocal<String> roleThreadLocal = new ThreadLocal<>();

    public static void setCurrentUserName(String userName) {
        threadLocal.set(userName);
    }

    public static String getCurrentUserName() {
        return threadLocal.get();
    }

    public static void removeCurrentUserName() {
        threadLocal.remove();
    }

    public static void setCurrentRole(String role) {
        roleThreadLocal.set(role);
    }

    public static String getCurrentRole() {
        return roleThreadLocal.get();
    }

    public static void removeCurrentRole() {
        roleThreadLocal.remove();
    }

}
