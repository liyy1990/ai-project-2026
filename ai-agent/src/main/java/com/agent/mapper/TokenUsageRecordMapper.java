package com.agent.mapper;

import com.agent.pojo.entity.TokenUsageRecord;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Mapper
public interface TokenUsageRecordMapper extends BaseMapper<TokenUsageRecord> {

    /**
     * 获取调用明细分页
     * @param page 分页参数
     * @param scene 场景
     * @param model 模型
     * @return 分页结果
     */
    IPage<TokenUsageRecord> selectUsagePage(IPage<TokenUsageRecord> page,
                                           @Param("scene") String scene,
                                           @Param("model") String model);

    /**
     * 获取区间汇总：按 场景+模型 分组
     * @param start 开始时间
     * @param end 结束时间
     * @return 汇总结果
     */
    List<Map<String, Object>> selectRangeSummary(@Param("start") LocalDateTime start,
                                                 @Param("end") LocalDateTime end);
}
