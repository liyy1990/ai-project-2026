package com.agent.controller.recruitment.node;

import com.agent.common.enums.ApproveEnum;
import com.agent.common.enums.EducationEnum;
import com.agent.common.enums.ResumeStatusEnum;
import com.agent.common.enums.WorkYearEnum;
import com.agent.pojo.dto.CandidateResumeDto;
import com.agent.pojo.dto.ResumeScoringDto;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import lombok.extern.slf4j.Slf4j;

import java.util.Map;

/**
 * @Author LiYuanYuan
 * @Description: 筛选简历节点
 * @Version 1.0
 */
@Slf4j
public class ScreenResumeNode implements NodeAction {
    private static final int MIN_WORK_YEARS = 3;

    @Override
    public Map<String, Object> apply(OverAllState state) throws Exception {
        CandidateResumeDto personResume = state.value("resumeObj")
                .map(v -> (CandidateResumeDto) v)
                .orElseThrow(() -> new IllegalAccessException("简历不存在，无法筛选"));

        // 对简历进行筛选评分
        ResumeScoringDto result = new ResumeScoringDto();
        result.setWorkYearsScore(WorkYearEnum.getWorkYearsScore(personResume.getWorkYears()));
        result.setEducationScore(EducationEnum.getEducationScore(personResume.getEducation()));
        result.setSkillMatchScore(calculateBasicSkillScore(personResume));

        // 综合评分（加权）
        double overall = result.getWorkYearsScore() * 0.3
                + result.getEducationScore() * 0.3
                + result.getSkillMatchScore() * 0.4;
        result.setOverallScore(overall);

        // 硬性门槛：工作年限 < 3年 直接拒绝
        if (personResume.getWorkYears() < MIN_WORK_YEARS) {
            result.setDecision(ApproveEnum.REJECT.getCode());
            result.setReason("工作年限不满足要求（" + personResume.getWorkYears()
                    + "年 < " + MIN_WORK_YEARS + "年）");
            log.info("[节点: screen_resume] 初筛未通过:{}", result.getReason());
        }
        // 软性门槛：综合分 >= 80 通过, 50-80 勉强通过, 50以下 未通过
        if (overall >= 80) {
            result.setDecision(ApproveEnum.PASS.getCode());
            result.setReason("通过初筛，进入AI深度评估");
            log.info("[筛选简历节点] 初筛通过:综合分={}", overall);
        } else if (overall >= 50) {
            result.setDecision(ApproveEnum.PASS.getCode());
            result.setReason("综合分较低但达到最低标准，进入AI评估");
            log.info("[筛选简历节点] 勉强通过:综合分={}", overall);
        }else{
            result.setDecision(ApproveEnum.REJECT.getCode());
            result.setReason("综合分较低，未通过初筛");
            log.info("[筛选简历节点] 初筛未通过:综合分={}", overall);
        }
        log.info("[筛选简历节点] 最终决策:{}", result.getDecision());

        return Map.of(
                "screeningResult", result,// 筛选结果详情
                "screening_decision", result.getDecision(),// 筛选决策：pass/reject（独立字段，避免与终态 final_decision 冲突）
                "status", ResumeStatusEnum.FILTER_PASS.getCode()
        );
    }

    private int calculateBasicSkillScore(CandidateResumeDto personResume) {
        // 有技能列表就给基础分
        if (personResume.getSkills() == null || personResume.getSkills().length == 0) {
            return 50;
        }
        // 技能列表越多，分越高
        return Math.min(100, personResume.getSkills().length * 10);
    }
}
