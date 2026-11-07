package com.agent.common.enums;

import lombok.Getter;

/**
 * 审批结果枚举
 * @Author LiYuanYuan
 * @Description: 审批结果枚举
 * @Version 1.0
 */
@Getter
public enum ApproveEnum {
    //筛选结果
    PASS("pass", "审批通过"),
    REJECT("reject", "审批拒绝"),
    SKIP("skip", "审批跳过"),
    ;

    private String code;
    private String desc;

    ApproveEnum(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }
}