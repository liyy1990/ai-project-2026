package com.agent.core.tools.sqltoos;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
public class ListTablesTool {
    private final JdbcTemplate jdbcTemplate;

    public ListTablesTool(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Tool(description = "列出数据库中所有可用的表名。在生成 SQL 之前必须先调用此工具。")
    public List<String> listTables() {
        String sql = "SELECT TABLE_NAME FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_SCHEMA = DATABASE()";
        log.info("[ListTablesTool] 开始查询数据库表列表, SQL: {}", sql);
        List<String> tables = jdbcTemplate.queryForList(sql, String.class);
        log.info("[ListTablesTool] 查询完成, 共找到 {} 张表: {}", tables.size(), tables);
        return tables;
    }
}
