package com.agent.core.agent;

import com.agent.core.skills.SkillsExecutionEngine;
import com.agent.core.tools.traveltools.HotelSearchTool;
import com.agent.core.tools.traveltools.RoutePlannerTool;
import com.agent.core.tools.traveltools.WeatherQueryTool;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.agent.hook.skills.SkillsAgentHook;
import com.alibaba.cloud.ai.graph.checkpoint.savers.MemorySaver;
import com.alibaba.cloud.ai.graph.skills.registry.filesystem.FileSystemSkillRegistry;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.SimpleLoggerAdvisor;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.support.ToolCallbacks;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * @Author LiYuanYuan
 * @Description: 技能 Agent 配置，集成 FileSystemSkillRegistry + SkillsAgentHook，实现技能自动加载、路由与热重载
 * @Version 1.0
 */
@Configuration
@ConditionalOnProperty(prefix = "agent.skills", name = "enabled", havingValue = "true", matchIfMissing = true)
public class SkillsAgent {

    private static final String SYSTEM_PROMPT = """
            你是一个技能增强型助手，能够根据用户意图自动匹配并调用已注册的技能（Skills）。
            技能以 SKILL.md 形式定义，包含 frontmatter（name/description）和完整指令正文。
            你的任务流程：
            1. 分析用户输入，判断是否匹配已注册的技能。
            2. 若匹配，先调用 read_skill 读取技能完整指令，并严格按指令执行；编排型技能要求依次 read_skill 其依赖的子技能。
            3. 技能对应的业务工具会在你读取该技能后自动可用，严格使用工具返回的真实数据，禁止编造天气、距离、耗时、价格。
            4. 若无技能匹配，直接以通用助手身份回答用户。
            5. 将最终结果以清晰、结构化的 Markdown 返回给用户。
            """;

    private final ChatModel chatModel;
    private final SkillsExecutionEngine skillsExecutionEngine;
    private final String skillsDir;
    private final boolean enableLogging;

    /** 旅行规划业务工具（@Tool 注解的 Spring Bean） */
    private final WeatherQueryTool weatherQueryTool;
    private final RoutePlannerTool routePlannerTool;
    private final HotelSearchTool hotelSearchTool;

    public SkillsAgent(ChatModel chatModel,
                       SkillsExecutionEngine skillsExecutionEngine,
                       @Value("${agent.skills.base-dir}") String skillsDir,
                       @Value("${agent.skills.enable-logging:true}") boolean enableLogging,
                       WeatherQueryTool weatherQueryTool,
                       RoutePlannerTool routePlannerTool,
                       HotelSearchTool hotelSearchTool) {
        this.chatModel = chatModel;
        this.skillsExecutionEngine = skillsExecutionEngine;
        this.skillsDir = skillsDir;
        this.enableLogging = enableLogging;
        this.weatherQueryTool = weatherQueryTool;
        this.routePlannerTool = routePlannerTool;
        this.hotelSearchTool = hotelSearchTool;
    }

    /**
     * 文件系统技能注册表
     */
    @Bean
    public FileSystemSkillRegistry fileSystemSkillRegistry() {
        return FileSystemSkillRegistry.builder()
                .projectSkillsDirectory(skillsDir)
                .autoLoad(true)
                .build();
    }

    /**
     * 技能 Agent Hook：将 SkillRegistry 注入 ReactAgent，实现自动路由与渐进式加载。
     * <p>groupedTools 的 key 必须与 SKILL.md frontmatter 中的 name 一致：
     * LLM 调用 read_skill("weather-query") 后，框架才会把对应工具动态加入可调用列表，
     * 实现"读技能 → 暴露该技能专属工具"的渐进式工具暴露。</p>
     */
    @Bean
    public SkillsAgentHook skillsAgentHook(FileSystemSkillRegistry skillRegistry) {
        // 出行规划编排技能：读取该技能后同时暴露天气 + 路线两个工具
        List<ToolCallback> travelToolApiTools = new ArrayList<>();
        travelToolApiTools.addAll(Arrays.asList(ToolCallbacks.from(weatherQueryTool)));
        travelToolApiTools.addAll(Arrays.asList(ToolCallbacks.from(routePlannerTool)));

        Map<String, List<ToolCallback>> groupedTools = Map.of(
                "weather-query", List.of(ToolCallbacks.from(weatherQueryTool)),
                "route-planner", List.of(ToolCallbacks.from(routePlannerTool)),
                "hotel-search", List.of(ToolCallbacks.from(hotelSearchTool)),
                "travel-tool-api", travelToolApiTools
        );
        return SkillsAgentHook.builder()
                .skillRegistry(skillRegistry)
                .autoReload(true)
                .groupedTools(groupedTools)
                .build();
    }

    /**
     * 技能增强 ReactAgent：集成 SkillsAgentHook，LLM 自动匹配技能并执行
     */
    @Bean("skillsReactAgent")
    public ReactAgent skillsReactAgent(SkillsAgentHook skillsAgentHook) {
        return ReactAgent.builder()
                .name("skillsReactAgent")
                .systemPrompt(SYSTEM_PROMPT)
                .chatClient(ChatClient.builder(chatModel)
                        .defaultAdvisors(SimpleLoggerAdvisor.builder().build())
                        .build())
                .hooks(skillsAgentHook)
                .saver(new MemorySaver())
                .enableLogging(enableLogging)
                .build();
    }

    /**
     * 暴露 SkillsExecutionEngine 供 Agent 在技能执行时调用 Python 脚本
     */
    public SkillsExecutionEngine getSkillsExecutionEngine() {
        return skillsExecutionEngine;
    }
}
