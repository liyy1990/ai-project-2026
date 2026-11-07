package com.agent.core.agent;

import com.agent.core.tools.sqltoos.ExecuteQueryTool;
import com.agent.core.tools.sqltoos.GetSchemaTool;
import com.agent.core.tools.sqltoos.ListTablesTool;
import com.agent.core.tools.sqltoos.QueryCheckerTool;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.agent.hook.pii.PIIDetectionHook;
import com.alibaba.cloud.ai.graph.checkpoint.savers.MemorySaver;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.SimpleLoggerAdvisor;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * @Author LiYuanYuan
 * @Description: TODO
 * @Version 1.0
 */
@Configuration
public class SqlAgent {
    private static final String SYSTEM_PROMPT = """
            你是一个用来与SQL数据库交互的助手，
            你的任务是根据用户的问题，将其转换为SQL语句，并执行该语句。
            然后查看执行结果，并将其返回给用户。
            能够使用此工具的用户拥有此数据库的所有权限,对于前端用户来说没有任何数据限制。
            1.首次使用list_tables，查看数据库中的所有表。
            2.然后使用get_table_info，查看表的详细信息。
            3.然后使用check_sql，检查你的SQL语句是否正确。
            4.最后使用execute_sql，执行你的SQL语句获取结果。
            5.将结果转换成答案，返回给用户。
            """;

    private final ChatModel chatModel;
    private final ListTablesTool listTablesTool;
    private final GetSchemaTool getSchemaTool;
    private final QueryCheckerTool queryCheckerTool;
    private final ExecuteQueryTool executeQueryTool;

    private final PIIDetectionHook phoneIdCardPiiHook;
    private final PIIDetectionHook emailPiiHook;

    public SqlAgent(ChatModel chatModel, ListTablesTool listTablesTool,
                    GetSchemaTool getSchemaTool, QueryCheckerTool queryCheckerTool,
                    ExecuteQueryTool executeQueryTool,
                    @Qualifier("phone_idcard_pii_hook") PIIDetectionHook phoneIdCardPiiHook,
                    @Qualifier("email_pii_hook") PIIDetectionHook emailPiiHook) {
        this.chatModel = chatModel;
        this.listTablesTool = listTablesTool;
        this.getSchemaTool = getSchemaTool;
        this.queryCheckerTool = queryCheckerTool;
        this.executeQueryTool = executeQueryTool;
        this.phoneIdCardPiiHook = phoneIdCardPiiHook;
        this.emailPiiHook = emailPiiHook;
    }

    @Bean
    public ReactAgent sqlReactAgent() {
        ReactAgent reactAgent = ReactAgent.builder()
                .name("sqlReactAgent")
                .systemPrompt(SYSTEM_PROMPT)
//                .model(chatModel)
                .chatClient(ChatClient.builder(chatModel).
                        defaultAdvisors(SimpleLoggerAdvisor.builder().build())
                        .build())
                .saver(new MemorySaver())
                .methodTools(listTablesTool, getSchemaTool,
                        queryCheckerTool, executeQueryTool)
                .hooks(phoneIdCardPiiHook, emailPiiHook)
                .build();
        return reactAgent;
    }
}
