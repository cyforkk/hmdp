package com.hmdp.mq;

import com.hmdp.config.RabbitConfig;
import com.hmdp.entity.Follow;
import com.hmdp.service.IFollowService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

import static com.hmdp.utils.RedisConstants.FEED_KEY;

/**
 * ClassName: BlogConsumer
 * Package: com.hmdp.mq
 * Description:
 *
 * @Author Cyforkk
 * @Create 2025/11/24 下午3:18
 * @Version 1.0
 */
@Slf4j
@Component
public class BlogConsumer {
    @Autowired
    private IFollowService followService;
    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    @RabbitListener(queues = RabbitConfig.BLOG_QUEUE)
    public void listenBlogMsg(Map<String, Object> msg) {
        log.info("接收到笔记推送消息: {}", msg);

        // 1. 解析消息
        Long blogId = Long.valueOf(msg.get("blogId").toString());
        Long authorId = Long.valueOf(msg.get("authorId").toString());
        long time = Long.valueOf(msg.get("time").toString());

        // 2. 查询该作者的所有粉丝
        // select user_id from tb_follow where follow_user_id = ?
        List<Follow> follows = followService.query().eq("follow_user_id", authorId).list();

        // 3. 推送给所有粉丝 (写入 Redis)
        // 这里虽然是循环，但是是在后台消费者里做的，不会卡住前台用户
        for (Follow follow : follows) {
            Long fanId = follow.getUserId();
            String key = FEED_KEY + fanId;
            // ZADD key score member
            stringRedisTemplate.opsForZSet().add(key, blogId.toString(), time);
        }

        log.info("笔记推送完成，共推送给 {} 位粉丝", follows.size());
    }
}
