package com.ai.enums;

import lombok.Getter;

/**
 * 操作日志类型
 */
@Getter
public enum OperateTypeEnum {

    /** 未指定，由解析器按接口路径与请求方式推断 */
    AUTO("自动识别"),
    /** 查询类：列表、详情、状态轮询等只读接口，不落库 */
    QUERY("查询类"),
    /** 编辑类：新增、删除、修改类接口 */
    EDIT("编辑类"),
    /** 模型访问类：调用大模型、Agent、RAG、工具链的接口 */
    MODEL("模型访问类");

    private final String desc;

    OperateTypeEnum(String desc) {
        this.desc = desc;
    }
}
