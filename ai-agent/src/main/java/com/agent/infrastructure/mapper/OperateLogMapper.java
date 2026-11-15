package com.agent.infrastructure.mapper;

import com.ai.entity.OperateLog;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * Agent 操作日志 Mapper：复用 ai-rag 的 ai_operate_log 实体与表结构
 */
@Mapper
public interface OperateLogMapper extends BaseMapper<OperateLog> {
}
