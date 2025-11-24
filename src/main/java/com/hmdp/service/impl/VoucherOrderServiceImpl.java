package com.hmdp.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.hmdp.config.RabbitConfig;
import com.hmdp.dto.Result;
import com.hmdp.entity.SeckillVoucher;
import com.hmdp.entity.User;
import com.hmdp.entity.VoucherOrder;
import com.hmdp.mapper.VoucherOrderMapper;
import com.hmdp.service.IVoucherOrderService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hmdp.utils.RedisIdWorker;
import com.hmdp.utils.SimpleRedisLock;
import com.hmdp.utils.UserHolder;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.aop.framework.AopContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.connection.stream.*;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.PostConstruct;
import javax.annotation.PreDestroy;
import javax.annotation.Resource;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
@Slf4j
@Service
public class VoucherOrderServiceImpl extends ServiceImpl<VoucherOrderMapper, VoucherOrder> implements IVoucherOrderService {
    @Autowired
    private SeckillVoucherServiceImpl seckillVoucherService;
    @Autowired
    private RedisIdWorker redisIdWorker;
    @Resource
    private StringRedisTemplate stringRedisTemplate;
    @Resource
    @Qualifier("redissonClient1")
    private RedissonClient redissonClient;
    @Autowired
    private RabbitTemplate rabbitTemplate; // 注入 RabbitMQ

    private static final DefaultRedisScript<Long> SECKILL_SCRIPT;

    static {
        SECKILL_SCRIPT = new DefaultRedisScript<>();
        SECKILL_SCRIPT.setLocation(new ClassPathResource("seckill.lua"));
        SECKILL_SCRIPT.setResultType(Long.class);
    }

    @Override
    public Result seckillVoucher(Long voucherId) {
        //获取用户
        Long userId = UserHolder.getUser().getId();
        long orderId = redisIdWorker.nextId("order");
        // 1.执行lua脚本
        Long result = stringRedisTemplate.execute(
                SECKILL_SCRIPT,
                Collections.emptyList(),
                voucherId.toString(), userId.toString(), String.valueOf(orderId)
        );
        int r = result.intValue();
        // 2.判断结果是否为0
        if (r != 0) {
            // 2.1.不为0 ，代表没有购买资格
            return Result.fail(r == 1 ? "库存不足" : "不能重复下单");
        }
        Map<String, Object> msg = new HashMap<>();
        msg.put("userId", userId);
        msg.put("voucherId", voucherId);
        msg.put("orderId", orderId);
        // 发送！(参数：队列名，消息对象)
        rabbitTemplate.convertAndSend(RabbitConfig.SECKILL_QUEUE, msg);
        // 3.返回订单id
        return Result.ok(orderId);
    }

    @Override
    public void createVoucherOrder(Long userId, Long voucherId, Long orderId) {
        // 1. 获取分布式锁
        // 为什么要加锁？虽然 Redis 预减了，但 MQ 可能会因为网络波动重试消息。
        // 如果两条一样的消息同时进来，不加锁就会扣两次库存，下两个单。
        RLock lock = redissonClient.getLock("lock:order:" + userId);

        // 2. 尝试获取锁
        // 这里不需要等待时间，如果拿不到锁，说明已经有一个线程在处理这个用户的单了，直接返回
        boolean isLock = lock.tryLock();
        if (!isLock) {
            log.error("不允许重复下单");
            return;
        }

        try {
            // 3. 【关键】获取代理对象，调用事务方法
            // 如果直接调用 this.createOrderInDB(...)，Spring 的事务注解 @Transactional 会失效！
            // 必须引入 aspectjweaver 依赖，并开启 @EnableAspectJAutoProxy(exposeProxy = true)
            IVoucherOrderService proxy = (IVoucherOrderService) AopContext.currentProxy();
            proxy.createOrderInDB(userId, voucherId, orderId);

        } finally {
            // 4. 释放锁
            lock.unlock();
        }
    }

    /**
     * 真正的数据库操作方法（事务控制）
     * 必须是 public，否则代理对象无法调用
     */
    @Transactional
    public void createOrderInDB(Long userId, Long voucherId, Long orderId) {
        // 1. 一人一单校验 (兜底)
        // 虽然 Lua 查过 Redis 了，但数据库才是最终真理。
        int count = query().eq("user_id", userId).eq("voucher_id", voucherId).count();
        if (count > 0) {
            log.error("该用户已经购买过一次");
            return;
        }

        // 2. 扣减数据库库存
        // CAS 乐观锁：update ... set stock = stock - 1 where id = ? and stock > 0
        boolean success = seckillVoucherService.update()
                .setSql("stock = stock - 1")
                .eq("voucher_id", voucherId)
                .gt("stock", 0) // 只要库存大于0就能扣
                .update();

        if (!success) {
            log.error("数据库库存扣减失败");
            return;
        }

        // 3. 创建订单
        VoucherOrder voucherOrder = new VoucherOrder();
        // 订单 ID (从 MQ 传过来的)
        voucherOrder.setId(orderId);
        // 用户 ID
        voucherOrder.setUserId(userId);
        // 代金券 ID
        voucherOrder.setVoucherId(voucherId);

        save(voucherOrder);
    }
}
