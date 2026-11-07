package com.ai.advisors;

import org.springframework.ai.document.Document;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.AdvisorChain;
import org.springframework.ai.chat.client.advisor.api.BaseAdvisor;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.util.CollectionUtils;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * @Author LiYuanYuan
 * @Description: 元数据感知问答顾问
 * @Version 1.0
 */
public class MetadataAwareQuestionAnswerAdvisor implements BaseAdvisor {

    // 提示词：根据上下文和历史信息，不要使用外部知识，回答用户的问题。
    // 如果上下文和历史信息中没有用户的问题，就告诉用户不能回答用户的问题
    private static final PromptTemplate DEFAULT_PROMPT_TEMPLATE = new PromptTemplate("""
			{query}

			Context information is below, surrounded by ---------------------

			---------------------
			{question_answer_context}
			---------------------

			Given the context and provided history information and not prior knowledge,
			reply to the user comment. If the answer is not in the context, inform
			the user that you can't answer the question.
			""");

    /**
     * 前置处理：根据检索到的文档和用户消息，构建包含元数据的提示词
     * @param chatClientRequest
     * @param advisorChain
     * @return
     */
    @Override
    public ChatClientRequest before(ChatClientRequest chatClientRequest, AdvisorChain advisorChain) {
        //检索到的文档
        List<Document> documentList
                = (List<Document>)chatClientRequest.context().get(QuestionAnswerAdvisor.RETRIEVED_DOCUMENTS);

        // 用户消息
        String userMessage = (String) chatClientRequest.context().get("userMessage");

        if (!CollectionUtils.isEmpty(documentList)) {
            String questionAnswerContext = documentList.stream().map(doc->doc.getText()+"\n文件来源："+doc.getMetadata().getOrDefault("source","unknown"))
                    .collect(Collectors.joining(System.lineSeparator()));

            String augmentUserMessage = DEFAULT_PROMPT_TEMPLATE.render(Map.of("query", userMessage, "question_answer_context", questionAnswerContext));

            return chatClientRequest.mutate()
                    .prompt(chatClientRequest.prompt().augmentUserMessage(augmentUserMessage))
                    .build();

        }

        return chatClientRequest;
    }

    @Override
    public ChatClientResponse after(ChatClientResponse chatClientResponse, AdvisorChain advisorChain) {
        return chatClientResponse;
    }

    /**
     * 优先级最低、因为要保证负责RAG的questionAnswerAdvisor执行完.才能拿到文档信息
     * 为什么不直接设置MAX_VALUE， 因为ChatModelCallAdvisor（负责实际调用AI模型的advisor）使用了Integer.MAX_VALUE，
     * 如果在他之后，AI对话完成不会执行
     * @return
     */
    @Override
    public int getOrder() {
        return Integer.MAX_VALUE - 1;
    }
}
