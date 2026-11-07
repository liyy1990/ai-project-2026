package com.agent.core.tools.sqltoos;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class GetSchemaTool {

    private final JdbcTemplate jdbcTemplate;

    public GetSchemaTool(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Tool(description = "获取指定表的详细结构信息（列名、数据类型），用于了解如何编写查询语句。")
    public String getSchema(@ToolParam(description = "要查询结构的表名") String tableName) {
        String sql = "SELECT COLUMN_NAME, DATA_TYPE, IS_NULLABLE, COLUMN_KEY, COLUMN_DEFAULT FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ?";
        log.info("[GetSchemaTool] 开始查询表结构, 表名: {}, SQL: {}", tableName, sql);
        List<Map<String, Object>> columns = jdbcTemplate.queryForList(sql, tableName);
        log.info("[GetSchemaTool] 查询完成, 表 {} 共 {} 列: {}", tableName, columns.size(), columns);
        return columns.toString();
    }
}
