package com.hmdp.mq;

import com.hmdp.config.RabbitConfig;
import com.hmdp.service.IVoucherOrderService;
import com.rabbitmq.client.Channel; // 注意导包
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders; // 注意导包
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.util.Map;

@Slf4j
@Component
public class SeckillConsumer {

    @Autowired
    private IVoucherOrderService voucherOrderService;

    // 监听 seckill.queue 队列
    @RabbitListener(queues = RabbitConfig.SECKILL_QUEUE)
    public void listenSeckillMsg(Map<String, Object> msg) {
        log.info("接收到秒杀消息: {}", msg);

        // 1. 解析消息
        Long userId = Long.valueOf(msg.get("userId").toString());
        Long voucherId = Long.valueOf(msg.get("voucherId").toString());
        Long orderId = Long.valueOf(msg.get("orderId").toString());

        // 2. 调用业务层写数据库
        // 注意：这里调用你 Service 里原本那个 createVoucherOrder 方法
        // 那个方法里应该包含了 Redisson 加锁的逻辑，不要删掉了！
        try {
            voucherOrderService.createVoucherOrder(userId, voucherId, orderId);
        } catch (Exception e) {
            log.error("订单处理异常", e);
            // 实际生产中这里可能需要记录异常表，或者人工介入
        }
    }
}