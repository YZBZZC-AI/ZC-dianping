package com.ld.dianping.service.impl;
import static com.ld.dianping.utils.RedisConstants.LOCK_ORDER_KEY;

import java.util.Collections;

import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;

import com.ld.dianping.config.RabbitMQConfig;
import com.ld.dianping.dto.Result;
import com.ld.dianping.dto.SeckillOrderMessage;
import com.ld.dianping.service.ISeckillVoucherService;
import com.ld.dianping.service.IVoucherOrderService;
import com.ld.dianping.utils.RedisIdWorker;
import com.ld.dianping.utils.UserHolder;
import lombok.extern.slf4j.Slf4j;
import jakarta.annotation.Resource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.core.io.ClassPathResource;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ld.dianping.entity.VoucherOrder;
import com.ld.dianping.mapper.VoucherOrderMapper;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
@Service
@Slf4j
public class VoucherOrderServiceimpl extends ServiceImpl<VoucherOrderMapper, VoucherOrder> implements IVoucherOrderService {

    @Resource
    private ISeckillVoucherService seckillVoucherService;

    @Resource
    private RedisIdWorker redisIdWorker;

    @Resource
    private RedissonClient redissonClient;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Resource
    private RabbitTemplate rabbitTemplate;
    
    private static final DefaultRedisScript<Long> SECKILL_SCRIPT;

    static {
        SECKILL_SCRIPT = new DefaultRedisScript<>();
        SECKILL_SCRIPT.setLocation(new ClassPathResource("seckill.lua"));
        SECKILL_SCRIPT.setResultType(Long.class);
    }


    @Override
    public Result seckillVoucher(Long voucherId) {
           // 从当前登录用户上下文中获取用户ID
           Long userId = UserHolder.getUser().getId();
    
           // 使用全局唯一ID生成器生成订单ID
           long orderId = redisIdWorker.nextId("order");
           // 执行Lua脚本进行库存扣减和重复下单校验（原子操作），传入优惠券ID、用户ID、订单ID
           Long result = stringRedisTemplate.execute(
             SECKILL_SCRIPT,
             Collections.emptyList(),
             voucherId.toString(),
             userId.toString(),
             String.valueOf(orderId)
           );
           // 将Lua脚本返回的结果转为int类型
           int resultInt = result.intValue();

           // 判断结果是否为0（0表示校验通过）
           if(resultInt !=0) {
               // 根据返回码（1或2）向前端返回失败信息：“库存不足”或“不能重复下单”
               return Result.fail(resultInt == 1 ? "库存不足" : "不能重复下单");
           }
           // 校验通过，创建秒杀订单消息对象，封装订单ID、用户ID、优惠券ID
           SeckillOrderMessage message = new SeckillOrderMessage(orderId, userId, voucherId);
           // 通过RabbitTemplate将消息发送到指定的交换机，并使用路由键
           rabbitTemplate.convertAndSend(
            RabbitMQConfig.SECKILL_ORDER_EXCHANGE,
            RabbitMQConfig.SECKILL_ORDER_ROUTING_KEY,
            message
           );
           log.info("📤 秒杀订单消息已发送: {}", message);
           // 向前端返回订单ID，表示请求已受理
           return Result.ok(message);
    }


    @Override
    public void createVoucherOrder(VoucherOrder voucherOrder) {
            // 从传入的订单对象中获取用户ID
            Long userId = voucherOrder.getUserId();
            // 从传入的订单对象中获取优惠券ID
            Long voucherId = voucherOrder.getVoucherId();
            // 创建分布式锁对象，锁的key格式为 "lock:order:" + 用户ID（确保同一用户的订单串行处理）
            RLock lock = redissonClient.getLock(LOCK_ORDER_KEY+userId);
            // 尝试获取锁（非阻塞，获取不到立即返回false）
            boolean isLock = lock.tryLock();
            if(!isLock) {
                // 如果获取锁失败，说明该用户已有订单正在处理，记录错误日志并直接返回（不创建订单）
                log.error("用户 {} 已有订单正在处理，无法重复下单", userId);
                return;
            }
            // 进入try块，准备执行核心业务逻辑
            try{
            // 二次检查：查询数据库中该用户是否已经购买过该优惠券（防止Lua脚本校验因某些原因失效）
            Long count = query().eq("user_id", userId).eq("voucher_id", voucherId).count();
            if(count > 0){
                log.error("用户 {} 已购买过优惠券 {}", userId, voucherId);
                return;
            }
            boolean success = seckillVoucherService.update()
                    .setSql("stock = stock - 1") // 执行扣减库存操作
                    .eq("voucher_id", voucherId) // 条件：优惠券ID匹配
                    .gt("stock", 0) // 条件：库存必须大于0，确保不会超卖
                    .update();
            if(!success) {
                log.error("优惠券 {} 库存不足，用户 {} 无法下单", voucherId, userId);
                return;
            }
            save(voucherOrder);
            log.info("订单 {} 创建成功，用户 {} 购买了优惠券 {}", voucherOrder.getId(), userId, voucherId);
            }finally{
                lock.unlock();  // 确保锁在finally块中被释放
            }
    }
    
    
}
