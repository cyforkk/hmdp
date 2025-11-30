package com.hmdp.listener;

import com.github.benmanes.caffeine.cache.Cache;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class ShopCacheListener {

    @Autowired
    private Cache<String, Object> caffeineCache;

    // SpEL表达式：#{temporaryQueue.name} 会自动获取 Config 中定义的那个随机队列名
    @RabbitListener(queues = "#{temporaryQueue.name}")
    public void clearLocalCache(String shopId) {
        log.info("收到广播，准备清除本地缓存，店铺ID：{}", shopId);
        
        String key = "cache:shop:" + shopId;
        
        // 清除 Caffeine 中的数据
        caffeineCache.invalidate(key);
        
        log.info("本地缓存已清除：{}", key);
    }
}