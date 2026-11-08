package com.ai.enums;

import lombok.Getter;

/**
 * @Author LiYuanYuan
 * @Description: TODO
 * @Version 1.0
 */
@Getter
public enum FileTypeEnum {
    knowledge_file("01","知识库"),
    resume_file("02","简历"),
    finance_file("03","金融模块"),
    ;

    FileTypeEnum(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    private String code;
    private String desc;
}
