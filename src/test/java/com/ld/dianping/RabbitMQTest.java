package com.ld.dianping;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
public class RabbitMQTest {

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Test
    void testRabbitMQConnection() {
        String queueName = "test.queue";
        String message = "Hello RabbitMQ";
        rabbitTemplate.convertAndSend(queueName, message);
        System.out.println("📤 消息已发送: " + message);
        
        // 等待几秒钟，确保消费者有机会处理消息
        try {
            Thread.sleep(3000);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
    }
}