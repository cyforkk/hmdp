package com.hmdp;

import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.boot.test.context.SpringBootTest;

import javax.annotation.Resource;

/**
 * ClassName: RedissonTest
 * Package: com.hmdp
 * Description:
 *
 * @Author Cyforkk
 * @Create 2025/10/23 下午7:49
 * @Version 1.0
 */
@Slf4j
@SpringBootTest
public class RedissonTest {
    @Resource
    private RedissonClient redissonClient1;

    @Resource
    private RedissonClient redissonClient2;

    private RLock lock;

    @BeforeEach
    public void setUp() {
        RLock lock1 = redissonClient1.getLock("order");
        RLock lock2 = redissonClient2.getLock("order");
        // 创建一个联锁   multiLick
        lock = redissonClient1.getMultiLock(lock1, lock2);
    }

    @Test
    public void method1() {
        boolean isLock = lock.tryLock();
        if (!isLock) {
            log.error("获取锁失败");
            return;
        }
        try {
            log.info("获取锁成功");
            method2();
        } finally {
            log.info("释放锁1成功");
            lock.unlock();
        }
    }

    @Test
    public void method2() {
        boolean isLock = lock.tryLock();
        if (!isLock) {
            log.error("获取锁失败");
            return;
        }
        try {
            log.info("获取锁成功");

        } finally {
            log.info("释放锁1成功");
            lock.unlock();
        }
    }
}
