package com.ai.service.impl;

import com.ai.constant.ApplicationConstant;
import com.ai.entity.HotWord;
import com.ai.mapper.HotWordMapper;
import com.ai.pojo.dto.HotWordDTO;
import com.ai.service.HotWordService;
import com.ai.service.RedisService;
import com.ai.utils.WordSegmenter;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 热门词服务实现
 * <p>
 * 实时：用户提问 → jieba 分词 → Redis ZSet 频次累加<br>
 * 定时落库逻辑见 {@link com.ai.timer.HotWordsScheduler}
 */
@Slf4j
@Service
public class HotWordServiceImpl extends ServiceImpl<HotWordMapper, HotWord> implements HotWordService {

    @Autowired
    private RedisService redisService;

    @Override
    public void accumulate(String message, String businessType) {
        List<String> words = WordSegmenter.segment(message);
        if (words.isEmpty()) {
            return;
        }
        try {
            for (String word : words) {
                // ZSet key 按业务类型区分，如 hot_word_zset:RAG
                String zsetKey = ApplicationConstant.HOT_WORD_ZSET + ":" + businessType;
                redisService.zIncrBy(zsetKey, word, 1);
            }
        } catch (Exception e) {
            log.error("[hot-word] 实时累加失败, businessType={}, words={}", businessType, words, e);
        }
    }

    @Override
    public List<HotWordDTO> getTopN(int topN) {
        List<HotWordDTO> result = new ArrayList<>();
        try {
            // 汇总所有业务类型的 ZSet，合并频次后取 TopN
            java.util.Map<String, Integer> merged = new java.util.HashMap<>();
            for (String biz : new String[]{"RAG", "AGENT", "FINANCE_RAG", "FINANCE_AGENT"}) {
                String zsetKey = ApplicationConstant.HOT_WORD_ZSET + ":" + biz;
                Set<ZSetOperations.TypedTuple<Object>> tuples = redisService.zRevRangeWithScores(zsetKey, 0, topN - 1);
                if (tuples == null) continue;
                for (ZSetOperations.TypedTuple<Object> t : tuples) {
                    if (t.getValue() == null || t.getScore() == null) continue;
                    String word = t.getValue().toString();
                    merged.merge(word, t.getScore().intValue(), Integer::sum);
                }
            }
            merged.entrySet().stream()
                    .sorted((a, b) -> b.getValue() - a.getValue())
                    .limit(topN)
                    .forEach(e -> result.add(HotWordDTO.builder()
                            .word(e.getKey())
                            .countNum(e.getValue())
                            .build()));
        } catch (Exception e) {
            log.error("[hot-word] 获取 TopN 失败", e);
        }
        return result;
    }

    @Override
    public void clean() {
        for (String biz : new String[]{"RAG", "AGENT", "FINANCE_RAG", "FINANCE_AGENT"}) {
            redisService.del(ApplicationConstant.HOT_WORD_ZSET + ":" + biz);
        }
        redisService.del(ApplicationConstant.HOT_WORD_CACHE);
    }
}
