package com.hmdp.config;

import org.springframework.amqp.core.*;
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
    // 定义广播交换机名称
    public static final String SHOP_UPDATE_EXCHANGE = "shop.update.fanout";


    // 1. 声明 Fanout (广播) 交换机
    @Bean
    public FanoutExchange shopUpdateExchange() {
        return new FanoutExchange(SHOP_UPDATE_EXCHANGE);
    }

    // 2. 定义一个临时队列 (AnonymousQueue)
    // 只要服务重启，这个队列名字就会变，且旧的自动删除。
    // 这样每个微服务节点都能拥有自己独特的一个队列，用来接收广播。
    @Bean
    public Queue temporaryQueue() {
        return new AnonymousQueue();
    }

    // 3. 绑定队列到交换机
    @Bean
    public Binding binding(Queue temporaryQueue, FanoutExchange shopUpdateExchange) {
        return BindingBuilder.bind(temporaryQueue).to(shopUpdateExchange);
    }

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