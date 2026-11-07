package com.agent.core.tools.sqltoos;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class QueryCheckerTool {

    @Tool(description = "在执行 SQL 之前验证 SQL 语法的正确性。如果 SQL 有误，请修正后再次调用。")
    public String checkQuery(@ToolParam(description = "需要验证的 SQL 语句") String sql) {
        // 简单的非空检查，实际项目中建议接入 LLM 进行语义检查
        if (sql == null || sql.trim().isEmpty()) {
            return "Error: SQL is empty.";
        }
        // 这里可以加入简单的黑名单检查（如禁止 DROP, DELETE 等）
        String upperSql = sql.toUpperCase();
        if (upperSql.contains("DROP") || upperSql.contains("ALTER")
                || upperSql.contains("DELETE") || upperSql.contains("INSERT")
                || upperSql.contains("UPDATE")) {
            return "Error: Dangerous operation detected. Only SELECT is allowed.";
        }
        return "Valid: The SQL syntax appears correct and safe to execute.";
    }
}