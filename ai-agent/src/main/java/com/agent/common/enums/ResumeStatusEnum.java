package com.agent.common.enums;

import com.ai.enums.ErrorTypeEnum;
import lombok.Getter;

/**
 * @Author LiYuanYuan
 * @Description: 简历状态枚举
 * @Version 1.0
 */
@Getter
public enum ResumeStatusEnum {
    //简历节点
    PARSED("parsed", "简历已解析"),
    SCORED("scored", "简历已综合评分"),
    FILTER_PASS("filter_pass", "简历已筛选通过"),
    FILTER_REJECT("filter_reject", "简历筛选未通过"),

    //岗位评分节点
    FEND_SCORED("fend_scored", "前端岗位已评分"),
    JAVA_SCORED("java_scored", "java岗位已评分"),
    ALGORITHM_SCORED("algorithm_scored", "算法岗位已评分"),
    EXPERIENCE_SCORED("experience_scored", "往经验已评分"),
    CULTURE_SCORED("culture_scored", "文化契合度已评分"),

    //笔试阶段
    SENT_QUESTIONS("sent_questions", "已发送面试题"),
    INTERVIEW_QUESTIONS_GENERATED("interview_questions_generated", "已生成笔试题"),
    ANSWER_SCORED("answer_scored", "笔试答案已评分"),
    ANSWER_REJECTED("answer_rejected", "笔试未通过"),

    //面试阶段
    FIRST_INTERVIEWED("first_interviewed", "已完成第一轮面试"),
    SECOND_INTERVIEWED("second_interviewed", "已完成第二轮面试"),
    HR_INTERVIEWED("hr_interviewed", "已完成HR面试"),

    //offer阶段
    OFF_GENERATED("off_generated", "已生成offer"),
    OFFER_SENT("offer_sent", "已发送offer"),
    OFFER_REJECTED("offer_rejected", "候选人已拒绝offer"),
    REJECTED("rejected", "已拒绝"),
    ;


    private String code;
    private String desc;

    ResumeStatusEnum(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }
    }
