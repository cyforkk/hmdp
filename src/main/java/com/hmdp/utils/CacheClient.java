package com.hmdp.utils;

import cn.hutool.core.util.BooleanUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.hmdp.entity.Shop;
import lombok.Value;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

import static com.hmdp.utils.RedisConstants.*;

/**
 * ClassName: CacheClient
 * Package: com.hmdp.utils
 * Description:
 *
 * @Author Cyforkk
 * @Create 2025/10/19 下午8:26
 * @Version 1.0
 */
@Slf4j
@Component
public class CacheClient {

    private final StringRedisTemplate stringRedisTemplate;

    private static final ExecutorService CATCH_REBUILD_EXECUTOR = Executors.newFixedThreadPool(10);


    public CacheClient(StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
    }

    public void set(String key, Object value, Long time, TimeUnit  unit){
        stringRedisTemplate.opsForValue().set(key, JSONUtil.toJsonStr(value), time, unit);
    }

    public void setWithLogicExpire(String key, Object value, Long time, TimeUnit  unit){
        // 逻辑过期
        RedisData redisData = new RedisData();
        redisData.setData(value);
        redisData.setExpireTime(LocalDateTime.now().plusSeconds(unit.toSeconds( time)));
        stringRedisTemplate.opsForValue().set(key, JSONUtil.toJsonStr(redisData));
    }

    //缓存穿透
    public <R, ID> R queryWithPassThrough(
            String keyPrefix, ID id, Class<R> type,
            Function<ID, R> dbFallBack,Long time, TimeUnit  unit) {
        // 1. 查询redis缓存
        String key = keyPrefix + id;
        // 2. redis中是否存在
        String json = stringRedisTemplate.opsForValue().get(key);
        // 3. 存在且非空，返回
        if (StrUtil.isNotBlank(json)) {
            return JSONUtil.toBean(json, type);
        }
        // 4. 判断是否为空值（已缓存的空值）
        if (json != null) {
            return null;
        }
        // 5. 不存在，根据id查询数据库
        R r = dbFallBack.apply(id);
        // 6. 数据库不存在，保存空值到缓存
        if (r == null) {
            stringRedisTemplate.opsForValue().set(key, "", CACHE_NULL_TTL, TimeUnit.MINUTES);
            return null;

        }
        // 7. 存在，写入redis缓存
        this.set(key, r, time, unit);
        // 8. 返回
        return r;
    }



    public <R, ID> R queryWithLogicalExpire(
            String keyPrefix, ID id , Class<R> type,
            Function<ID, R> dbFallBack, Long time, TimeUnit unit) {
        // 1. 查询redis缓存
        String key = keyPrefix + id;
        // 2. redis中是否存在
        String json = stringRedisTemplate.opsForValue().get(key);
        // 3. 是否存在,不存在
        if (StrUtil.isBlank(json)) {
            //return null;
            // 缓存不存在，查询数据库并重建缓存
            R r = dbFallBack.apply(id);
            if (r != null) {
                this.setWithLogicExpire(key, r, time, unit);
            }
            return r;
        }
        // 存在，json反序列化对象
        RedisData redisData = JSONUtil.toBean(json, RedisData.class);
        R r = JSONUtil.toBean((JSONObject) redisData.getData(), type);
        LocalDateTime expireTime = redisData.getExpireTime();
        // 判断是否过期
        if (expireTime.isAfter(LocalDateTime.now())) {
            // 未过期
            return r;
        }
        // 已过期，需要缓存重建
        // 缓冲重建
        // 获取互斥锁
        String lockKey = LOCK_SHOP_KEY + id;
        boolean isLock = tryLock(lockKey);
        if(isLock){
            CATCH_REBUILD_EXECUTOR.submit(() -> {
                try {
                    // 查询数据库
                    R r1 = dbFallBack.apply(id);
                    // 写入redis缓存
                    this.setWithLogicExpire(key, r1, time, unit);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                } finally {
                    // 释放锁
                    unLock(lockKey);
                }

            });
        }
        // 8. 返回
        return r;
    }

    private boolean tryLock(String key) {
        Boolean flag = stringRedisTemplate.opsForValue().setIfAbsent(key, "1", 10, TimeUnit.SECONDS);
        // 不能直接返回，拆箱有可能出现空指针异常
        return BooleanUtil.isTrue(flag);

    }

    private void unLock(String key) {
        stringRedisTemplate.delete(key);
    }
}
