package com.agent.core.tools.sqltoos;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
public class ExecuteQueryTool {

    private final JdbcTemplate jdbcTemplate;

    public ExecuteQueryTool(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Tool(description = "Execute a validated SQL SELECT query and return the results. Only use this for read-only queries.")
    public List<Map<String, Object>> executeQuery(
            @ToolParam(description = "The validated SQL SELECT query to execute") String sqlQuery) {
        // Basic safety check to prevent destructive operations
        String trimmed = sqlQuery.trim().toUpperCase();
        if (trimmed.startsWith("INSERT") || trimmed.startsWith("UPDATE") || 
            trimmed.startsWith("DELETE") || trimmed.startsWith("DROP")) {
            return List.of(Map.of("error", "Destructive operations are not allowed via this tool."));
        }
        
        return jdbcTemplate.queryForList(sqlQuery);
    }
}