package com.hmdp.config;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

@Configuration
public class CaffeineConfig {

    @Bean
    public Cache<String, Object> caffeineCache() {
        return Caffeine.newBuilder()
                .initialCapacity(100) // 初始大小
                .maximumSize(1000)    // 最大缓存个数，防止内存溢出
                .expireAfterWrite(10, TimeUnit.SECONDS) // 写入10秒后过期 (核心：热点数据不需要存太久)
                .build();
    }
}