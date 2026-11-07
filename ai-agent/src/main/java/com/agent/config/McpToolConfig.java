package com.agent.config;

import com.agent.core.tools.filestools.DeleteFileTool;
import com.agent.core.tools.filestools.MyListFilesTool;
import com.agent.core.tools.sqltoos.ExecuteQueryTool;
import com.agent.core.tools.sqltoos.GetSchemaTool;
import com.agent.core.tools.sqltoos.ListTablesTool;
import com.agent.core.tools.sqltoos.QueryCheckerTool;
import com.agent.core.tools.traveltools.HotelSearchTool;
import com.agent.core.tools.traveltools.RoutePlannerTool;
import com.agent.core.tools.traveltools.WeatherQueryTool;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MCP Server 工具注册
 * 将 @Tool 工具 Bean 经 MethodToolCallbackProvider 暴露，
 * spring-ai-starter-mcp-server-webmvc 会自动把该 Provider 注册进 MCP Server
 * （SSE 端点：/sse 连接 + /mcp/message 消息），供 ai-finance 等 MCP Client 消费。
 * 注：WeatherMethodTool 为演示 mock（固定返回"晴，25度"），不对外暴露。
 */
@Configuration
public class McpToolConfig {

    @Bean
    public ToolCallbackProvider agentMcpToolCallbackProvider(MyListFilesTool myListFilesTool,
                                                             DeleteFileTool deleteFileTool,
                                                             ListTablesTool listTablesTool,
                                                             GetSchemaTool getSchemaTool,
                                                             QueryCheckerTool queryCheckerTool,
                                                             ExecuteQueryTool executeQueryTool,
                                                             HotelSearchTool hotelSearchTool,
                                                             RoutePlannerTool routePlannerTool,
                                                             WeatherQueryTool weatherQueryTool) {
        return MethodToolCallbackProvider.builder()
                .toolObjects(myListFilesTool, deleteFileTool, listTablesTool, getSchemaTool,
                        queryCheckerTool, executeQueryTool, hotelSearchTool, routePlannerTool, weatherQueryTool)
                .build();
    }
}
