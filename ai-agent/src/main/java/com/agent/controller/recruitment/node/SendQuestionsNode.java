package com.agent.controller.recruitment.node;

import com.agent.common.enums.ResumeStatusEnum;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import lombok.extern.slf4j.Slf4j;

import java.util.Map;

/**
 * @Author LiYuanYuan
 * @Description: 发送 考题 节点
 * @Version 1.0
 */
@Slf4j
public class SendQuestionsNode implements NodeAction {
    @Override
    public Map<String, Object> apply(OverAllState state) throws Exception {
        String candidateName = state.value("candidateName")
                .map(Object::toString)
                .orElse("候选人");
        String questions = state.value("interview_questions")
                .map(Object::toString)
                .orElse("面试题生成失败，请重试或使用默认面试题");

        /* TODO 发送面试题 */

        log.info("[发送面试题节点]发送面试题给：{}，面试题：{}", candidateName, questions);

        return Map.of("status", ResumeStatusEnum.SENT_QUESTIONS.getCode(),
                "interview_questions", questions,
                "candidateName", candidateName);
    }
}
