package com.ld.dianping.mq;

import static com.ld.dianping.utils.RedisConstants.FEED_KEY;

import java.io.IOException;
import java.util.List;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ld.dianping.config.RabbitMQConfig;
import com.ld.dianping.dto.FeedPushMessage;
import com.ld.dianping.entity.Follow;
import com.ld.dianping.service.IFollowService;
import com.rabbitmq.client.Channel;

import lombok.extern.slf4j.Slf4j;

@Component
@Slf4j
public class FeedPushConsumer {
    @Autowired
    private IFollowService followService;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @RabbitListener(queues = RabbitMQConfig.FEED_PUSH_QUEUE)
    public void handlePushMessage(FeedPushMessage feedPushMessage,Channel channel,Message message) throws IOException {
              Long authorId = feedPushMessage.getAuthorId();
               Long blogId = feedPushMessage.getBlogId();
               int pageSize = 500;
               int current = 1;
               boolean hasMore = true;
        try {
              
               while(hasMore){
                Page<Follow> page = followService.lambdaQuery()
                        .eq(Follow::getFollowUserId, authorId)
                        .page(new Page<>(current, pageSize));
                 List<Follow> followList = page.getRecords();
                 if (followList.isEmpty()) {
                     break;
                 }
                 stringRedisTemplate.executePipelined((RedisCallback<Object>) connection -> {
                     long now = System.currentTimeMillis();
                     for( Follow follow : followList){
                        Long followUserId = follow.getUserId();
                        if(followUserId.equals(authorId)){
                            continue;
                        }
                        String key = FEED_KEY + followUserId;
                        connection.zAdd(key.getBytes(),now, blogId.toString().getBytes());
                        connection.zRemRange(key.getBytes(), 0, -1001);
                     }
                     return null;
                 });
                hasMore = page.hasNext();
                current++;
               }
           channel.basicAck(message.getMessageProperties().getDeliveryTag(), false);
           log.info("Feed推送完成：笔记{}已推送给作者{}的所有粉丝", blogId, authorId);
        } catch (Exception e) {
           log.error("Feed推送失败，笔记ID：{}，作者ID：{}", blogId, authorId, e);
           channel.basicNack(message.getMessageProperties().getDeliveryTag(), false,true);
        }
    }
        
}
