package com.agent.controller.agent;

import com.agent.service.AiRagUpstreamService;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.agent.flow.agent.SequentialAgent;
import com.alibaba.cloud.ai.graph.exception.GraphRunnerException;
import com.alibaba.fastjson.JSONObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

/**
 * @Author LiYuanYuan
 * @Description: TODO
 * @Version 1.0
 */
@RestController
@RequestMapping("/muti_agent")
@Slf4j
@Tag(name = "MutiAgentController", description = "多Agent控制器")
public class MutiAgentController {

    @Autowired
    @Qualifier("sequential_agent")
    private SequentialAgent sequentialAgent;

    @Autowired
    private AiRagUpstreamService aiRagUpstreamService;


    @PostMapping("/financialAgent")
    @Operation(summary = "金融市场Agent", description = "顺序执行多个Agent，生成专业的专业的金融市场报告")
    public String financialAgent(@RequestParam("userQuestion") String userQuestion,
                                  @org.springframework.web.bind.annotation.RequestParam("threadId") String threadId) {
        // 热门词实时统计
        aiRagUpstreamService.accumulateHotWords(userQuestion, "AGENT");
        try {
            Optional<OverAllState> result = sequentialAgent.invoke(userQuestion);
            if (!result.isPresent()) {
                return "执行失败";
            }
            AtomicReference<String> context = new AtomicReference<>();
            OverAllState overAllState = result.get();
            // 1、执行第一个Agent，获取文章
            overAllState.value("article").ifPresent(value -> {
                if (value instanceof AssistantMessage) {
                    log.info("文章内容: {}", ((AssistantMessage) value).getText());
                }
            });
            // 2、执行第二个Agent，对文章进行评论
            overAllState.value("reviewed_article").ifPresent(value -> {
                if (value instanceof AssistantMessage) {
                    String text = ((AssistantMessage) value).getText();
                    log.info("评论内容: {}", text);
                    context.set(text);
                }
            });
            List<Message> messages = (List<Message>) result.get().value("messages").orElse(List.of());
            log.info("消息数量：{},所有工具调用和推理过程: {}", messages.size(),JSONObject.toJSONString(messages));
            return context.get();
        } catch (GraphRunnerException e) {
            log.error("执行失败，threadId：{}，userQuestion：{}",threadId,userQuestion,e);
            return "执行失败";
        }

    }


}
