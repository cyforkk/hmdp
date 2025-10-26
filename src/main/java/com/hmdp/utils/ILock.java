package com.hmdp.utils;

/**
 * ClassName: ILock
 * Package: com.hmdp.utils
 * Description:
 *
 * @Author Cyforkk
 * @Create 2025/10/22 下午1:05
 * @Version 1.0
 */
public interface ILock {
    /**
     * 尝试获取锁
     * @param timeoutSec 锁的过期时间
     * @return 是否获取成功
     */
    boolean tryLock(Long timeoutSec);
    /**
     * 释放锁
     */
    void unlock();
}
