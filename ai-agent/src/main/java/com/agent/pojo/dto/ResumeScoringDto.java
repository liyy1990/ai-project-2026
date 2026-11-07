package com.agent.pojo.dto;

import jdk.jfr.Description;
import lombok.*;

/**
 * @Author LiYuanYuan
 * @Description: 简历评分DTO
 * @Version 1.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ToString
public class ResumeScoringDto {

    @Description("筛选决策")
    private String decision;
    @Description("综合评分 (0-100)")
    private double overallScore;
    @Description("原因说明")
    private String reason;
    @Description("工作年限评分")
    private int workYearsScore;
    @Description("学历评分")
    private int educationScore;
    @Description("技能匹配评分")
    private int skillMatchScore;
}