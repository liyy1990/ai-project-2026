package com.finance.mapper;

import com.ai.entity.User;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 用户表（ai_user，与 ai-rag 同库）只读 Mapper：JWT 只携带 userName，
 * 资金计划 created_by/updated_by 需要用户 ID，这里按 userName 回查。
 */
@Mapper
public interface FinanceUserMapper extends BaseMapper<User> {
}
