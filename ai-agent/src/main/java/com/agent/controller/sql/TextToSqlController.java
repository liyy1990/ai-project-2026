package com.agent.controller.sql;

import com.agent.common.constant.ApplicationConstant;
import com.agent.common.utils.BaseResponse;
import com.agent.common.utils.ChatRequest;
import com.ai.enums.ErrorTypeEnum;
import com.ai.utils.BusinessException;
import com.alibaba.cloud.ai.graph.NodeOutput;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.exception.GraphRunnerException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * @Author LiYuanYuan
 * @Description: TODO
 * @Version 1.0
 */
@Slf4j
@RestController
@RequestMapping(ApplicationConstant.API_VERSION+"/sqlAgent")
@Tag(name = "SqlAgentController", description = "TextToSql助手")
public class TextToSqlController {

    private final ReactAgent sqlAgent;

    public TextToSqlController(@Qualifier("sqlReactAgent") ReactAgent sqlAgent) {
        this.sqlAgent = sqlAgent;
    }

    @PostMapping("/textToSql")
    @Operation(summary = "sql助手", description = "根据用户问题进行sql转换")
    public BaseResponse textToSql(@RequestBody ChatRequest request) {
        String sessionId = request.getSessionId();
        if (sessionId == null || sessionId.isEmpty()) {
            sessionId = UUID.randomUUID().toString();
        }
        String message = request.getMessage();
        RunnableConfig runnableConfig = RunnableConfig.builder()
                .addMetadata("session_id", sessionId)
                .build();
        try {
            NodeOutput nodeOutput = sqlAgent.invokeAndGetOutput(message, runnableConfig).orElse(null);
            if (nodeOutput == null) {
                throw new BusinessException(ErrorTypeEnum.SQL_AGENT_ERROR.getCode(), "sql助手调用失败，未返回有效输出");
            }
            OverAllState state = nodeOutput.state();

            Optional<Object> output = state.value("output");
            if (output.isPresent()) {
                return new BaseResponse(ErrorTypeEnum.SUCCESS.getCode(), String.valueOf(output.get()));
            }

            Optional<List<AssistantMessage>> messages = state.value("messages");
            if (messages.isPresent() && !messages.get().isEmpty()) {
                List<AssistantMessage> msgList = messages.get();
                // 找到非空文本的 AssistantMessage（最后一条优先）
                Collections.reverse(msgList);
                for (AssistantMessage msg : msgList) {
                    String text = (msg != null) ? msg.getText() : null;
                    if (text == null || text.isEmpty()) {
                        continue;
                    }
                    return new BaseResponse(ErrorTypeEnum.SUCCESS.getCode(), text);
                }

            }
        } catch (GraphRunnerException e) {
            log.error("[SqlAgent] sql助手调用失败 sessionId={}", sessionId, e);
            return new BaseResponse(ErrorTypeEnum.SQL_AGENT_ERROR.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("[SqlAgent] sql助手调用异常 sessionId={}", sessionId, e);
            return new BaseResponse(ErrorTypeEnum.SQL_AGENT_ERROR.getCode(), e.getMessage());
        }
        return new BaseResponse(ErrorTypeEnum.SQL_AGENT_ERROR.getCode(), "sql助手调用失败，未返回有效输出");

    }


}
