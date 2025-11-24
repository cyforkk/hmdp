package com.hmdp.config;

import org.springframework.amqp.core.Queue;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    // 1. 定义秒杀队列名
    public static final String SECKILL_QUEUE = "seckill.queue";
    // 2. 定义笔记推送队列名
    public static final String BLOG_QUEUE = "blog.queue";

    // 3. 消息转换器：把 Java 对象自动转成 JSON 字符串发给 MQ
    // 这样你在 RabbitMQ 管理后台能看懂消息内容，而不是乱码
    @Bean
    public MessageConverter messageConverter(){
        return new Jackson2JsonMessageConverter();
    }

    // 4. 创建秒杀队列 (持久化)
    @Bean
    public Queue seckillQueue(){
        return new Queue(SECKILL_QUEUE, true);
    }

    // 5. 创建笔记推送队列 (持久化)
    @Bean
    public Queue blogQueue(){
        return new Queue(BLOG_QUEUE, true);
    }
}