package com.ai.enums;

public enum ErrorTypeEnum {

    SUCCESS(00, "ok"),
    ERROR(01, "fail"),
    PARAMS_ERROR(40000, "请求参数错误"),
    NOT_LOGIN_ERROR(40100, "未登录"),
    NO_AUTH_ERROR(40101, "无权限"),
    NOT_FOUND_ERROR(40200, "请求数据不存在"),
    FORBIDDEN_ERROR(40300, "禁止访问"),

    SYSTEM_ERROR(50000, "系统内部异常"),
    OPERATION_ERROR(50001, "操作失败"),
    UPDATE_ERROR(50002,"更新失败"),
    DELETE_ERROR(50003,"删除失败"),

    FILE_UPLOAD_ERROR(60100,"上传文件失败"),
    FILE_DOWNLOAD_ERROR(60101,"下载文件失败"),
    FILE_DELETE_ERROR(60102,"删除文件失败"),
    FILE_LIST_ERROR(60103,"获取文件列表失败"),
    FILE_VECTORIZE_ERROR(60201,"向量化文件失败"),

    SQL_AGENT_ERROR(60310,"sql助手调用失败"),
    TRAVEL_AGENT_ERROR(60320,"旅行规划助手调用失败"),;



    /**
     * 状态码
     */
    private final int code;

    /**
     * 信息
     */
    private final String message;

    ErrorTypeEnum(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }

}
