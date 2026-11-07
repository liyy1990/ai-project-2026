package com.agent.pojo.dto;

import jdk.jfr.Description;

import java.util.List;

/**
 * @Author LiYuanYuan
 * @Description: 候选人简历信息
 * @Version 1.0
 */
import lombok.*;

/**
 * @Author LiYuanYuan
 * @Description: 候选人简历信息
 * @Version 1.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ToString
@Description("候选人简历")
public class CandidateResumeDto {

    @Description("候选人姓名")
    private String candidateName;
    @Description("手机号（敏感信息）")
    private String phone;
    @Description("邮箱（敏感信息）")
    private String email;
    @Description("学历（本科/硕士/博士）")
    private String education;
    @Description("毕业院校")
    private String school;
    @Description("专业")
    private String major;
    @Description("工作年限")
    private int workYears;
    @Description("当前公司")
    private String currentCompany;
    @Description("当前职位")
    private String currentPosition;
    @Description("技能列表")
    private String[] skills;
    @Description("自我介绍/简历摘要")
    private String selfIntroduction;
    @Description("期望薪资（K/月）")
    private int expectedSalary;
    @Description("简历来源")
    private String source;
    @Description("工作经历列表")
    private List<String> workExperience;

}
