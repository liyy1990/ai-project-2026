package com.agent.controller.recruitment.scorer;

import com.agent.common.enums.ResumeStatusEnum;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import lombok.extern.slf4j.Slf4j;

import java.util.Map;

/**
 * @Author LiYuanYuan
 * @Description: 简历评分汇总节点
 * @Version 1.0
 */
@Slf4j
public class ScoreAggregatorNode implements NodeAction {
    @Override
    public Map<String, Object> apply(OverAllState state) throws Exception {
        int skillScore = state.value("skill_score")
                .map(v -> Integer.parseInt(v.toString()))
                .orElse(50);
        int experienceScore = state.value("experience_score")
                .map(v -> Integer.parseInt(v.toString()))
                .orElse(50);
        int cultureScore = state.value("culture_score")
                .map(v -> Integer.parseInt(v.toString()))
                .orElse(50);

        String grade = calculateGrade(skillScore, experienceScore, cultureScore);

        String summary_message = "评分结果：\n"
                + "  技能分数：" + skillScore + " 分\n"
                + "  经验分数：" + experienceScore + " 分\n"
                + "  文化分数：" + cultureScore + " 分\n"
                + "  综合等级：" + grade + " 级";

        log.info("[评分汇总节点] 技能:{} 经验:{} 文化:{} 等级:{}", skillScore, experienceScore, cultureScore, grade);
        return Map.of("summary_message", summary_message,
                "score_grade", grade,
                "status", ResumeStatusEnum.SCORED.getCode());
    }

    private String calculateGrade(Integer skillScore, Integer experienceScore, Integer cultureScore) {
        Integer avg = (skillScore + experienceScore + cultureScore) / 3;
        if (avg >= 80) {
            return "A";
        } else if (avg >= 60) {
            return "B";
        } else {
            return "C";
        }
    }
}
