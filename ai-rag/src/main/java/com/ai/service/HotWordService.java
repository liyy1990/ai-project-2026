package com.ai.service;

import com.ai.entity.HotWord;
import com.ai.pojo.dto.HotWordDTO;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

/**
 * 热门词服务
 */
public interface HotWordService extends IService<HotWord> {

    /**
     * 实时累加：对用户提问分词，将关键词频次写入 Redis ZSet。
     *
     * @param message      用户提问
     * @param businessType 业务类型（RAG / AGENT / FINANCE_RAG / FINANCE_AGENT）
     */
    void accumulate(String message, String businessType);

    /**
     * 获取 TopN 热门词（从 Redis ZSet 读取）。
     *
     * @param topN 返回数量
     */
    List<HotWordDTO> getTopN(int topN);

    /**
     * 清空 Redis ZSet。
     */
    void clean();
}
