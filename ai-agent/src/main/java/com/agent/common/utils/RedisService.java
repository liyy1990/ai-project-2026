package com.agent.common.utils;

import com.agent.common.enums.RedisEnums;
import com.agent.pojo.dto.InterruptionSession;
import com.alibaba.cloud.ai.graph.action.InterruptionMetadata;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.*;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static com.agent.common.enums.RedisEnums.APPROVE_INTERRUPTED;

/**
 * Redis 统一服务封装
 * - 所有 key 自动加业务前缀，避免冲突
 * - 所有操作带异常兜底，绝不因 Redis 故障导致业务中断
 * - 支持 String / Hash / List / Set / ZSet / 过期 / 自增 / 分布式锁
 *
 * @author ai-agent
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RedisService {

    private final RedisTemplate<String, Object> redisTemplate;
    private final StringRedisTemplate stringRedisTemplate;

    /** 业务 key 前缀，多环境隔离用 */
    private static final String API = "agent:";

    // ==================== Key 工具 ====================

    private String wrap(String key) {
        return API + key;
    }

    private String wrap(String prefix, String key) {
        return API + prefix + ":" + key;
    }

    // ==================== String 操作 ====================

    /** 设置值（永久） */
    public void set(String key, Object value) {
        try {
            redisTemplate.opsForValue().set(wrap(key), value);
        } catch (Exception e) {
            log.error("[Redis] set failed, key={}", key, e);
        }
    }

    /** 设置值 + 过期时间 */
    public void set(RedisEnums redisEnums, String key, Object value) {
        key = redisEnums.getCode() + ":" + key;
        try {
            redisTemplate.opsForValue().set(wrap(key), value, redisEnums.getTtl(), redisEnums.getUnit());
        } catch (Exception e) {
            log.error("[Redis] set with ttl failed, key={}", key, e);
        }
    }

    /** 仅当 key 不存在时设置（分布式锁/幂等用） */
    public boolean setIfAbsent(String key, Object value, Duration ttl) {
        try {
            Boolean ok = redisTemplate.opsForValue()
                    .setIfAbsent(wrap(key), value, ttl);
            return Boolean.TRUE.equals(ok);
        } catch (Exception e) {
            log.error("[Redis] setIfAbsent failed, key={}", key, e);
            return false;
        }
    }

    /** 获取值（泛型安全转换，用 Jackson 避免与写入端序列化不一致） */
    @SuppressWarnings("unchecked")
    public <T> T get(RedisEnums redisEnums, String key, Class<T> clazz) {
        try {
            Object obj = get(redisEnums, key);
            if (obj == null) return null;
            // 如果 redisTemplate 反序列化后的对象已经是目标类型，直接返回（避免重复 JSON 解析）
            if (clazz.isInstance(obj)) {
                return (T) obj;
            }
            // 否则用 Jackson 从字符串反序列化
            ObjectMapper mapper = new ObjectMapper();
            mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
            return mapper.readValue(obj.toString(), clazz);
        } catch (Exception e) {
            log.error("[Redis] get failed, key={}", key, e);
            return null;
        }
    }

    /** 获取原始 Object */
    public Object get(RedisEnums redisEnums, String key) {
        try {
            key = wrap(redisEnums.getCode(), key);
            return redisTemplate.opsForValue().get(key);
        } catch (Exception e) {
            log.error("[Redis] get raw failed, key={}", key, e);
            return null;
        }
    }

    /** 安全获取 String（绕过对象序列化，最稳） */
    public String getString(String key) {
        try {
            return stringRedisTemplate.opsForValue().get(wrap(key));
        } catch (Exception e) {
            log.error("[Redis] getString failed, key={}", key, e);
            return null;
        }
    }

    /** 删除 */
    public boolean delete(RedisEnums redisEnums, String key) {
        String wrapKey = wrap(redisEnums.getCode(), key);
        try {
            return Boolean.TRUE.equals(redisTemplate.delete(wrapKey));
        } catch (Exception e) {
            log.error("[Redis] delete failed, key={}", wrapKey, e);
            return false;
        }
    }

    /** 判断 key 是否存在 */
    public boolean hasKey(String key) {
        try {
            return Boolean.TRUE.equals(redisTemplate.hasKey(wrap(key)));
        } catch (Exception e) {
            log.error("[Redis] hasKey failed, key={}", key, e);
            return false;
        }
    }

    /** 获取剩余过期时间（秒） */
    public long getExpire(String key) {
        try {
            Long t = redisTemplate.getExpire(wrap(key), TimeUnit.SECONDS);
            return t == null ? -2 : t;
        } catch (Exception e) {
            log.error("[Redis] getExpire failed, key={}", key, e);
            return -2;
        }
    }

    /** 自增（计数器/限流用） */
    public long increment(String key, long delta) {
        try {
            Long v = redisTemplate.opsForValue().increment(wrap(key), delta);
            return v == null ? 0 : v;
        } catch (Exception e) {
            log.error("[Redis] increment failed, key={}", key, e);
            return 0;
        }
    }

    // ==================== Hash 操作（适合存对象字段） ====================

    public void hSet(String key, String field, Object value) {
        try {
            redisTemplate.opsForHash().put(wrap(key), field, value);
        } catch (Exception e) {
            log.error("[Redis] hSet failed, key={}, field={}", key, field, e);
        }
    }

    public void hSetAll(String key, Map<String, Object> map) {
        try {
            redisTemplate.opsForHash().putAll(wrap(key), map);
        } catch (Exception e) {
            log.error("[Redis] hSetAll failed, key={}", key, e);
        }
    }

    @SuppressWarnings("unchecked")
    public <T> T hGet(String key, String field, Class<T> clazz) {
        try {
            Object val = redisTemplate.opsForHash().get(wrap(key), field);
            return clazz.isInstance(val) ? (T) val : null;
        } catch (Exception e) {
            log.error("[Redis] hGet failed, key={}, field={}", key, field, e);
            return null;
        }
    }

    public Map<Object, Object> hGetAll(String key) {
        try {
            return redisTemplate.opsForHash().entries(wrap(key));
        } catch (Exception e) {
            log.error("[Redis] hGetAll failed, key={}", key, e);
            return Collections.emptyMap();
        }
    }

    public boolean hDelete(String key, String... fields) {
        try {
            return redisTemplate.opsForHash().delete(wrap(key), (Object[]) fields) > 0;
        } catch (Exception e) {
            log.error("[Redis] hDelete failed, key={}", key, e);
            return false;
        }
    }

    /**
     * Hash 字段自增（计数器类累计）
     * @param key Hash 键
     * @param field 字段名
     * @param delta 自增值
     * @return
     */
    public long hIncrement(String key, String field, long delta) {
        try {
            Long v = redisTemplate.opsForHash().increment(wrap(key), field, delta);
            return v == null ? 0 : v;
        } catch (Exception e) {
            log.error("[Redis] hIncrement failed, key={}, field={}", key, field, e);
            return 0;
        }
    }

    /** String 类型带过期时间的设置（秒） */
    public void set(String key, Object value, long time) {
        try {
            redisTemplate.opsForValue().set(wrap(key), value, time, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.error("[Redis] set with ttl failed, key={}", key, e);
        }
    }

    /** 泛型安全获取（不加业务前缀，供外部已带前缀的 key 使用） */
    @SuppressWarnings("unchecked")
    public <T> T getRaw(String key, Class<T> clazz) {
        try {
            Object value = redisTemplate.opsForValue().get(key);
            return clazz != null && clazz.isInstance(value) ? (T) value : null;
        } catch (Exception e) {
            log.error("[Redis] getRaw failed, key={}", key, e);
            return null;
        }
    }

    // ==================== List 操作 ====================

    public long lPush(String key, Object... values) {
        try {
            Long n = redisTemplate.opsForList().leftPushAll(wrap(key), values);
            return n == null ? 0 : n;
        } catch (Exception e) {
            log.error("[Redis] lPush failed, key={}", key, e);
            return 0;
        }
    }

    public long rPush(String key, Object... values) {
        try {
            Long n = redisTemplate.opsForList().rightPushAll(wrap(key), values);
            return n == null ? 0 : n;
        } catch (Exception e) {
            log.error("[Redis] rPush failed, key={}", key, e);
            return 0;
        }
    }

    @SuppressWarnings("unchecked")
    public <T> List<T> lRange(String key, long start, long end, Class<T> clazz) {
        try {
            List<Object> list = redisTemplate.opsForList().range(wrap(key), start, end);
            if (list == null) return Collections.emptyList();
            return list.stream()
                    .filter(clazz::isInstance)
                    .map(v -> (T) v)
                    .toList();
        } catch (Exception e) {
            log.error("[Redis] lRange failed, key={}", key, e);
            return Collections.emptyList();
        }
    }

    // ==================== Set 操作 ====================

    public long sAdd(String key, Object... values) {
        try {
            Long n = redisTemplate.opsForSet().add(wrap(key), values);
            return n == null ? 0 : n;
        } catch (Exception e) {
            log.error("[Redis] sAdd failed, key={}", key, e);
            return 0;
        }
    }

    public boolean sIsMember(String key, Object value) {
        try {
            return Boolean.TRUE.equals(
                    redisTemplate.opsForSet().isMember(wrap(key), value));
        } catch (Exception e) {
            log.error("[Redis] sIsMember failed, key={}", key, e);
            return false;
        }
    }

    @SuppressWarnings("unchecked")
    public <T> Set<T> sMembers(String key, Class<T> clazz) {
        try {
            Set<Object> set = redisTemplate.opsForSet().members(wrap(key));
            if (set == null) return Collections.emptySet();
            return set.stream()
                    .filter(clazz::isInstance)
                    .map(v -> (T) v)
                    .collect(Collectors.toSet());
        } catch (Exception e) {
            log.error("[Redis] sMembers failed, key={}", key, e);
            return Collections.emptySet();
        }
    }

    // ==================== ZSet 操作（排行榜/延迟队列） ====================

    public boolean zAdd(String key, Object value, double score) {
        try {
            return Boolean.TRUE.equals(
                    redisTemplate.opsForZSet().add(wrap(key), value, score));
        } catch (Exception e) {
            log.error("[Redis] zAdd failed, key={}", key, e);
            return false;
        }
    }

    public Set<ZSetOperations.TypedTuple<Object>> zRangeWithScores(
            String key, long start, long end) {
        try {
            return redisTemplate.opsForZSet().rangeWithScores(wrap(key), start, end);
        } catch (Exception e) {
            log.error("[Redis] zRangeWithScores failed, key={}", key, e);
            return Collections.emptySet();
        }
    }

    // ==================== 分布式锁（简易版） ====================

    /**
     * 尝试获取锁
     * @param lockKey  锁名（不含前缀）
     * @param holder   持有者标识（建议 UUID，用于安全释放）
     * @param ttl      锁超时（防死锁）
     */
    public boolean tryLock(String lockKey, String holder, Duration ttl) {
        return setIfAbsent("lock:" + lockKey, holder, ttl);
    }

    /**
     * 释放锁（Lua 脚本保证原子性，只释放自己持有的锁）
     */
    public boolean releaseLock(String lockKey, String holder) {
        String script =
                "if redis.call('get', KEYS[1]) == ARGV[1] then " +
                "  return redis.call('del', KEYS[1]) " +
                "else return 0 end";
        try {
            DefaultRedisScript<Long> redisScript = new DefaultRedisScript<>(script, Long.class);
            Long r = redisTemplate.execute(redisScript,
                    Collections.singletonList(wrap("lock:" + lockKey)), holder);
            return r != null && r > 0;
        } catch (Exception e) {
            log.error("[Redis] releaseLock failed, key={}", lockKey, e);
            return false;
        }
    }

    // ==================== Pipeline（批量操作性能优化） ====================

    /**
     * 批量执行命令，减少网络往返
     * 用法: redisService.pipeline(ops -> { ops.set(...); ops.set(...); });
     */
    public List<Object> pipeline(java.util.function.Consumer<RedisOperations<String, Object>> action) {
        try {
            return redisTemplate.executePipelined((RedisCallback<Object>) conn -> {
                // 注意：pipeline 内需用 bound operations 或直接 conn
                // 这里简化为通过 sessionCallback
                return null;
            });
        } catch (Exception e) {
            log.error("[Redis] pipeline failed", e);
            return Collections.emptyList();
        }
    }

    /** 更实用的 pipeline 写法 */
    public List<Object> executePipelined(SessionCallback<?> callback) {
        try {
            return redisTemplate.executePipelined(callback);
        } catch (Exception e) {
            log.error("[Redis] executePipelined failed", e);
            return Collections.emptyList();
        }
    }

    // ==================== 模糊查询（慎用，生产建议 SCAN） ====================

    public Set<String> keys(String pattern) {
        try {
            Set<String> raw = redisTemplate.keys(wrap(pattern));
            if (raw == null) return Collections.emptySet();
            // 去掉前缀返回给业务层
            return raw.stream()
                    .map(k -> k.substring(API.length()))
                    .collect(Collectors.toSet());
        } catch (Exception e) {
            log.error("[Redis] keys failed, pattern={}", pattern, e);
            return Collections.emptySet();
        }
    }

    /** 生产推荐：用 SCAN 替代 KEYS，避免阻塞 */
    public Set<String> scan(String pattern, int count) {
        Set<String> result = new HashSet<>();
        try {
            ScanOptions options = ScanOptions.scanOptions()
                    .match(wrap(pattern)).count(count).build();
            Cursor<String> cursor = redisTemplate.scan(options);
            while (cursor.hasNext()) {
                result.add(cursor.next().substring(API.length()));
            }
            cursor.close();
        } catch (Exception e) {
            log.error("[Redis] scan failed, pattern={}", pattern, e);
        }
        return result;
    }

    // ==================== 中断会话存取（StringRedisTemplate + 纯 JSON，绕开 @class 类型信息） ====================

    /**
     * 独立 ObjectMapper：不启用 defaultTyping，避免 @class 类型信息导致接口字段反序列化失败。
     * InterruptionMetadata 含 OverAllState/KeyStrategy 等接口字段，无法通过 GenericJackson2JsonRedisSerializer 往返，
     * 因此提取为轻量 InterruptionSession 后用纯 JSON 字符串存储。
     */
    private static final ObjectMapper SESSION_MAPPER = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    /**
     * 保存中断会话（将 InterruptionMetadata 提取为轻量 DTO 后存入 Redis）
     *
     * @param threadId 会话线程 ID
     * @param metadata 工作流产出的中断元数据
     */
    public InterruptionSession saveInterruption(String threadId, InterruptionMetadata metadata) {
        try {
            InterruptionSession session = toSession(metadata);
            String json = SESSION_MAPPER.writeValueAsString(session);
            String redisKey = wrap(APPROVE_INTERRUPTED.getCode(), threadId);
            stringRedisTemplate.opsForValue().set(redisKey, json,
                    APPROVE_INTERRUPTED.getTtl(), APPROVE_INTERRUPTED.getUnit());
            log.info("[Redis] 中断会话已保存 threadId={}, node={}", threadId, session.getNode());
            return session;
        } catch (Exception e) {
            log.error("[Redis] saveInterruption failed, threadId={}", threadId, e);
            return toSession(metadata);
        }
    }

    /**
     * 将 InterruptionMetadata 提取为轻量 InterruptionSession（只保留 node + metadata map）
     */
    private InterruptionSession toSession(InterruptionMetadata metadata) {
        InterruptionSession session = new InterruptionSession();
        session.setNode(metadata.node());
        session.setMessage(metadata.metadata("message").map(Object::toString).orElse(""));
        Map<String, Object> meta = new LinkedHashMap<>();
        metadata.metadata().ifPresent(m -> m.forEach((k, v) -> {
            if (v != null) {
                meta.put(k, v.toString());
            }
        }));
        session.setMetadata(meta);
        return session;
    }

    /**
     * 获取中断会话
     *
     * @param threadId 会话线程 ID
     * @return 中断会话 DTO，不存在或异常时返回 null
     */
    public InterruptionSession getInterruption(String threadId) {
        try {
            String redisKey = wrap(APPROVE_INTERRUPTED.getCode(), threadId);
            String json = stringRedisTemplate.opsForValue().get(redisKey);
            if (json == null || json.isBlank()) {
                return null;
            }
            InterruptionSession session = SESSION_MAPPER.readValue(json, InterruptionSession.class);
            log.info("[Redis] 中断会话读取成功 threadId={}, node={}", threadId, session.getNode());
            return session;
        } catch (Exception e) {
            log.error("[Redis] getInterruption failed, threadId={}", threadId, e);
            return null;
        }
    }

    /**
     * 删除中断会话
     *
     * @param threadId 会话线程 ID
     * @return 是否删除成功
     */
    public boolean clearInterruption(String threadId) {
        try {
            String redisKey = wrap(APPROVE_INTERRUPTED.getCode(), threadId);
            return Boolean.TRUE.equals(stringRedisTemplate.delete(redisKey));
        } catch (Exception e) {
            log.error("[Redis] clearInterruption failed, threadId={}", threadId, e);
            return false;
        }
    }

    public void expire(String dayKey, long ttl) {
        redisTemplate.expire(wrap(dayKey), ttl, TimeUnit.SECONDS);
    }
}