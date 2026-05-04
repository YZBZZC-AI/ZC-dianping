package com.ld.dianping.mq;
import com.ld.dianping.config.RabbitMQConfig;
import com.ld.dianping.dto.SeckillOrderMessage;
import com.ld.dianping.entity.VoucherOrder;
import com.ld.dianping.service.IVoucherOrderService;


import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import com.rabbitmq.client.Channel;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
@Slf4j
@Component
@RequiredArgsConstructor
public class SeckillOrderConsumer {
    
    private final IVoucherOrderService voucherOrderService;

    @RabbitListener(queues = RabbitMQConfig.SECKILL_ORDER_QUEUE )
    @Transactional(rollbackFor = Exception.class)
    public void consume(SeckillOrderMessage message,Message amqpMessage, Channel channel) {
            try{
                log.info("接收到秒杀订单消息: {}", message);
                VoucherOrder voucherOrder = new VoucherOrder();
                voucherOrder.setId(message.getOrderId());
                voucherOrder.setUserId(message.getUserId());
                voucherOrder.setVoucherId(message.getVoucherId());
                voucherOrderService.createVoucherOrder(voucherOrder);
                channel.basicAck(amqpMessage.getMessageProperties().getDeliveryTag(), false);
            }catch (Exception e) {
                log.error("处理秒杀订单消息失败: {}", e.getMessage(), e);
                try {
                    channel.basicNack(amqpMessage.getMessageProperties().getDeliveryTag(), false, true);
                } catch (Exception ex) {
                    log.error("消息重试失败: {}", ex.getMessage(), ex);
                }
            }
    }

}
