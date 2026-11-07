package com.ai.enums;

/**
 * 用户角色枚举
 * admin：管理员，可访问全部功能并管理用户角色
 * Official：正式用户，可正常使用系统功能
 * casual：临时用户（新注册默认），只能浏览，不能进行任何操作
 */
public enum UserRoleEnum {

    ADMIN("admin", "管理员"),
    OFFICIAL("Official", "正式用户"),
    CASUAL("casual", "临时用户");

    private final String code;

    private final String desc;

    UserRoleEnum(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public String getCode() {
        return code;
    }

    public String getDesc() {
        return desc;
    }

    /**
     * 根据角色码解析，未知或为空一律按最小权限（临时用户）处理
     */
    public static UserRoleEnum of(String code) {
        if (code != null) {
            for (UserRoleEnum role : values()) {
                if (role.code.equalsIgnoreCase(code)) {
                    return role;
                }
            }
        }
        return CASUAL;
    }

    public static boolean isAdmin(String code) {
        return ADMIN == of(code);
    }

    public static boolean isCasual(String code) {
        return CASUAL == of(code);
    }
}
