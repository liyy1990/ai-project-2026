package com.agent.controller.recruitment.node;

import com.agent.common.enums.ResumeStatusEnum;
import com.agent.controller.recruitment.service.ResumeVectorService;
import com.agent.pojo.dto.CandidateResumeDto;
import com.agent.common.utils.FieldExtractorUtil;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.UserMessage;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * @Author LiYuanYuan
 * @Description: 解析简历节点
 *              简历来源优先级：① 向量库（用户手动选择的简历文件 resumeFileId）② 前端直接传入的文本（兼容旧调用）
 * @Version 1.0
 */
@Slf4j
public class ParseResumeNode implements NodeAction {

    private DashScopeChatModel chatModel;

    /** 简历向量库读取服务 */
    private final ResumeVectorService resumeVectorService;

    public ParseResumeNode(DashScopeChatModel chatModel, ResumeVectorService resumeVectorService) {
        this.chatModel = chatModel;
        this.resumeVectorService = resumeVectorService;
    }

    @Override
    public Map<String, Object> apply(OverAllState state) throws Exception {
        // 优先：用户手动选择的简历文件 → 从向量数据库读取全文
        String resumeFileId = state.value("resumeFileId")
                .map(Object::toString).orElse("");
        String resumeFileName = state.value("resumeFileName")
                .map(Object::toString).orElse("");

        String resumeText;
        if (!resumeFileId.isBlank()) {
            resumeText = resumeVectorService.readResumeText(resumeFileId);
            log.info("[解析简历节点] 已从向量数据库读取简历 fileId={} fileName={} 字符数={}",
                    resumeFileId, resumeFileName, resumeText.length());
        } else {
            // 兜底：兼容直接传入文本的旧调用（buildInputState 写入 key "input"，兼容历史 key "resumeText"）
            resumeText = state.value("input")
                    .map(Object::toString)
                    .filter(s -> !s.isBlank())
                    .or(() -> state.value("resumeText").map(Object::toString))
                    .orElse("");
        }

        if (resumeText.isBlank()) {
            // 避免空文本传入 ChatClient 触发 IllegalArgumentException("text cannot be null or empty")
            throw new IllegalStateException("简历内容为空：请选择已入库的简历文件（file_type=02）或传入简历文本");
        }

        // 初始化客户端
        ChatClient chatClient = ChatClient.builder(chatModel).build();

        // 解析简历文本
        CandidateResumeDto candidateResume = chatClient.prompt()
                .system("""
                        你是一位资深HR简历解析专家。请将用户提供的简历文本解析为结构化的 JSON 格式。 
                        如果某些字段无法从简历文本中提取，请使用合理的默认值。
                        请严格按照 JSON 格式输出，不要包含任何其他文本。
                        """)
                .user(resumeText)
                .call()
                .entity(CandidateResumeDto.class);

        log.info("[解析简历节点]收到 [{}] 的简历投递，解析完成，岗位：{} |学历: {} | {}年经验",
                candidateResume.getCandidateName(), candidateResume.getCurrentPosition(),
                candidateResume.getEducation(), candidateResume.getWorkYears());

        // 构建简历信息
        List<FieldExtractorUtil.FieldInfo> fieldInfos = FieldExtractorUtil.extractFields(candidateResume);
        StringBuilder resumeInfo = new StringBuilder();
        fieldInfos.forEach(fieldInfo -> {
            resumeInfo.append(fieldInfo.getFieldName()).append(": ")
                    .append(fieldInfo.getValue()).append(";\n");
        });

        Map<String, Object> result = new HashMap<>();
        result.put("resumeObj", candidateResume);// 简历
        result.put("resumeText", resumeText); // 简历原文（来自向量库或文本入参）
        result.put("candidateName", candidateResume.getCandidateName());// 姓名
        result.put("resumeInfo", resumeInfo); // 简历信息
        result.put("status", ResumeStatusEnum.PARSED.getCode()); // 状态
        result.put("messages", List.of(new UserMessage("收到简历投递，候选人: " + candidateResume.getCandidateName())));
        return result;
    }
}
