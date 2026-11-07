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
 * @Description: 生成面试题 节点
 * @Version 1.0
 */
@Slf4j
public class GenerateQuestionsNode implements NodeAction {

    private DashScopeChatModel chatModel;

    public GenerateQuestionsNode(DashScopeChatModel chatModel) {
        this.chatModel = chatModel;
    }
    @Override
    public Map<String, Object> apply(OverAllState state) throws Exception {

        String resumeInfo = state.value("resumeInfo").map(Object::toString).orElse("");
        String candidateName = state.value("candidateName").map(Object::toString).orElse("候选人");
        String scoreGrade = state.value("score_grade").map(Object::toString).orElse("B");

        String position = state.value("targetPosition")
                .map(Object::toString).orElse("通用岗位");

        ChatClient chatClient = ChatClient.builder(chatModel).build();

        String interview_questions = chatClient.prompt()
                .system("""
                        你是一位资深面试官，擅长根据候选人画像和目标岗位生成有针对性的面试题目。

                        生成规则：
                        1. 目标岗位：%s（所有题目必须围绕此岗位设计）
                        2. 候选人登记等级：%s（A级=高难度深挖，B级=中等，C级=基础验证）
                        3. 覆盖岗位核心技术、项目经验、文化适配三个维度
                        4. 每个维度生成 3-5 个问题
                        5. 问题应具体、可衡量、有区分度

                        输出格式：
                        ## 技术深度问题（5个）
                        1. ...
                        2. ...

                        ## 项目经验问题（4个）
                        1. ...
                        2. ...

                        ## 文化适配问题（3个）
                        1. ...
                        2. ...
                        """.formatted(position, scoreGrade))
                .user("""
                        请为投递【%s】岗位的候选人生成面试题：

                        候选人信息：%s

                        综合评分等级：%s
                """.formatted(position, resumeInfo, scoreGrade))
        .call()
        .content();

        log.info("[生成面试题节点] 生成面试题完成，岗位：{}，候选人：{}，综合评分等级：{}，面试题：{}",
                position, candidateName, scoreGrade, interview_questions);

        return Map.of("interview_questions", interview_questions,
                "candidateName", candidateName,
                "scoreGrade", scoreGrade,
                "status", ResumeStatusEnum.INTERVIEW_QUESTIONS_GENERATED.getCode()
                );
    }
}
