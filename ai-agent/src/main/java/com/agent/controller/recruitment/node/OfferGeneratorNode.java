package com.agent.controller.recruitment.node;

import com.agent.common.enums.ResumeStatusEnum;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;

import java.util.Map;

/**
 * @Author LiYuanYuan
 * @Description: 生成offer节点
 * @Version 1.0
 */
@Slf4j
public class OfferGeneratorNode implements NodeAction {

    private DashScopeChatModel chatModel;

    public OfferGeneratorNode(DashScopeChatModel chatModel) {
        this.chatModel = chatModel;
    }

    @Override
    public Map<String, Object> apply(OverAllState state) throws Exception {
        String candidateName = state.value("candidateName").map(Object::toString).orElse("候选人");
        String resumeInfo = state.value("resumeInfo").map(Object::toString).orElse("");
        String targetPosition = state.value("targetPosition")
                .map(Object::toString).orElse("通用岗位");

        String scoreGrade = state.value("score_grade").map(Object::toString).orElse("B");

        String firstResult = state.value("first_result").map(Object::toString).orElse("");
        String secondResult = state.value("second_result").map(Object::toString).orElse("");
        String hrResult = state.value("hr_result").map(Object::toString).orElse("");

        ChatClient chatClient = ChatClient.builder(chatModel).build();
        String offerContent = chatClient.prompt()
                .system("""
                        你是HR薪酬专家，负责根据候选人评估结果生成正式的Offer方案。

                        Offer内容应包含：
                        1. 建议职级和薪资范围
                        2. 入职时间
                        3. 试用期时长
                        4. 福利待遇概述
                        """)
                .user("""
                        请为以下候选人生成 Offer 方案：

                        候选人姓名：%s
                        目标岗位：%s
                        综合评分等级：%s

                        面试评估结果：
                        - 第一轮面试：%s
                        - 第二轮面试：%s
                        - HR面评估：%s
                        
                        请生成一份专业、有吸引力的Offer文案。
                        """.formatted(candidateName, targetPosition, scoreGrade,
                        firstResult.isEmpty() ? "暂无数据" : firstResult,
                        secondResult.isEmpty() ? "暂无数据" : secondResult,
                        hrResult.isEmpty() ? "暂无数据" : hrResult
                        ))
                .call()
                .content();

        log.info("[生成offer节点]生成offer内容: {}", offerContent);

        return Map.of(
                "offer_content", offerContent,
                "status", ResumeStatusEnum.OFF_GENERATED.getCode()
        );
    }
}
