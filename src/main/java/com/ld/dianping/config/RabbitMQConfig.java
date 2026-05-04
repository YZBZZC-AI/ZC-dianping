package com.ld.dianping.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;


@Configuration
public class RabbitMQConfig {
    public static final String SECKILL_ORDER_QUEUE = "seckill.order.queue";
    public static final String SECKILL_ORDER_EXCHANGE = "seckill.order.exchange";
    public static final String SECKILL_ORDER_ROUTING_KEY = "seckill.order";
    public static final String FEED_PUSH_QUEUE = "feed.push.queue";
    public static final String FEED_PUSH_EXCHANGE = "feed.push.exchange";
    public static final String FEED_PUSH_ROUTING_KEY = "feed.push";

    @Bean
    public Queue seckillOrderQueue() {
          return QueueBuilder.durable(SECKILL_ORDER_QUEUE).build();
    }

    @Bean
    public DirectExchange seckillOrederDirectExchange(){
        return ExchangeBuilder.directExchange(SECKILL_ORDER_EXCHANGE).durable(true).build();
    }

    @Bean
    public Binding seckillOrderBinding() {
        return
               BindingBuilder.bind(seckillOrderQueue())
                             .to(seckillOrederDirectExchange())
                            .with(SECKILL_ORDER_ROUTING_KEY);
    }

    @Bean
    public Queue feedPushQueue() {
          return QueueBuilder.durable(FEED_PUSH_QUEUE).build();
    }
    @Bean
    public DirectExchange feedPushDirectExchange(){
        return ExchangeBuilder.directExchange(FEED_PUSH_EXCHANGE).durable(true).build();
    }
     @Bean
    public Binding feedPushBinding() {
        return BindingBuilder.bind(feedPushQueue())
                .to(feedPushDirectExchange())
                .with(FEED_PUSH_ROUTING_KEY);
    }
    @Bean
    public MessageConverter messageConverter() {
    return new JacksonJsonMessageConverter();
    }

}
