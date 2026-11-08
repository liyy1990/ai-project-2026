package com.ai.timer;

import com.ai.constant.ApplicationConstant;
import com.ai.entity.HotWord;
import com.ai.mapper.HotWordMapper;
import com.ai.service.RedisService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Date;
import java.util.Set;

/**
 * 热门词定时任务
 * <p>
 * 每小时将 Redis ZSet 中的热词频次 upsert 到 ai_hot_word 表持久化。
 */
@Slf4j
@Component
public class HotWordsScheduler {

    @Autowired
    private HotWordMapper hotWordMapper;

    @Autowired
    private RedisService redisService;

    @Scheduled(cron = "0 0 * * * ?")
    public void flushToDb() {
        log.info("[hot-word] 定时落库开始");
        int count = 0;
        try {
            for (String biz : new String[]{"RAG", "AGENT", "FINANCE_RAG", "FINANCE_AGENT"}) {
                String zsetKey = ApplicationConstant.HOT_WORD_ZSET + ":" + biz;
                // 取全部（0 到 -1 表示全部）
                Set<ZSetOperations.TypedTuple<Object>> tuples = redisService.zRevRangeWithScores(zsetKey, 0, -1);
                if (tuples == null) continue;
                for (ZSetOperations.TypedTuple<Object> t : tuples) {
                    if (t.getValue() == null || t.getScore() == null) continue;
                    String word = t.getValue().toString();
                    int countNum = t.getScore().intValue();

                    // upsert：按 word + businessType 唯一键更新或插入
                    HotWord existing = hotWordMapper.selectOne(new LambdaQueryWrapper<HotWord>()
                            .eq(HotWord::getWord, word)
                            .eq(HotWord::getBusinessType, biz));
                    if (existing != null) {
                        existing.setCountNum(countNum);
                        existing.setUpdateTime(new Date());
                        hotWordMapper.updateById(existing);
                    } else {
                        HotWord hotWord = HotWord.builder()
                                .word(word)
                                .countNum(countNum)
                                .businessType(biz)
                                .createTime(new Date())
                                .updateTime(new Date())
                                .build();
                        hotWordMapper.insert(hotWord);
                    }
                    count++;
                }
            }
            log.info("[hot-word] 定时落库完成，共处理 {} 条", count);
        } catch (Exception e) {
            log.error("[hot-word] 定时落库失败", e);
        }
    }
}
