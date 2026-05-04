package com.ld.dianping.utils;

import cn.hutool.core.util.BooleanUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.ld.dianping.service.impl.UserInfoServiceImpl;
import io.lettuce.core.RedisClient;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import com.baomidou.mybatisplus.core.toolkit.StringUtils;

import ch.qos.logback.core.util.StringUtil;

import java.time.LocalDateTime;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import org.redisson.api.RBloomFilter;
import org.redisson.api.RedissonClient;
import static com.ld.dianping.utils.RedisConstants.CACHE_NULL_TTL;
import static com.ld.dianping.utils.RedisConstants.LOCK_SHOP_KEY;


@Slf4j
@Component
public class CacheClient {

    private final UserInfoServiceImpl userInfoServiceImpl;

    private final StringRedisTemplate stringRedisTemplate;

    private static final ExecutorService CACHE_REBUILD_EXECUTOR = Executors.newFixedThreadPool(10);
    
    @Autowired
    private RedissonClient redissonClient;



    public CacheClient(StringRedisTemplate stringRedisTemplate, UserInfoServiceImpl userInfoServiceImpl) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.userInfoServiceImpl = userInfoServiceImpl;
    }

    public void set(String key, Object value, Long time, TimeUnit unit) {
        stringRedisTemplate.opsForValue().set(key, JSONUtil.toJsonStr(value), time, unit);
    }

    public void setWithLogicalExpire(String key, Object value, Long time, TimeUnit unit) {
        // 设置逻辑过期
        RedisData redisData = new RedisData();
        redisData.setData(value);
        redisData.setExpireTime(LocalDateTime.now().plusSeconds(unit.toSeconds(time)));
        // 写入Redis
        stringRedisTemplate.opsForValue().set(key, JSONUtil.toJsonStr(redisData));
    }

    public <R,ID> R queryWithPassThrough(
        String keyPrefix, ID id, Class<R> type, Function<ID,R> dbFallback, Long time, TimeUnit unit){
        // String idStr = String.valueOf(id);
        // RBloomFilter<String> bloomFilter = gBloomFilter();
        // if(!bloomFilter.contains(idStr)){
        //     log.debug("BloomFilter says id {} does not exist, skip DB", idStr);
        //     return null;
        // }
        String key = keyPrefix + id;
        String json = stringRedisTemplate.opsForValue().get(key);
        if(StringUtils.isNotBlank(json)){
             return JSONUtil.toBean(json, type);
        }
        if(json != null){
            return null;
        }
        R r = dbFallback.apply(id);
        if(r == null){
            stringRedisTemplate.opsForValue().set(key, "", CACHE_NULL_TTL, TimeUnit.MINUTES);
            return null;
        }
        this.set(key, r, time, unit);
        return r;
    }
    private boolean tryLock(String key) {
        Boolean flag = stringRedisTemplate.opsForValue().setIfAbsent(key, "1", 10, TimeUnit.SECONDS);
        return BooleanUtil.isTrue(flag);
    }

    private void unlock(String key) {
        stringRedisTemplate.delete(key);
    }

    public <R, ID> R queryWithLogicalExpire(
        String keyPrefix, ID id, Class<R> type, Function<ID,R> dbFallback, Long time, TimeUnit unit){
            String key = keyPrefix + id;
            String json = stringRedisTemplate.opsForValue().get(key);
            if(StringUtils.isBlank(json)){
                return null;
            }
            RedisData redisData = JSONUtil.toBean(json, RedisData.class);
            R r = JSONUtil.toBean((JSONObject)redisData.getData(), type);
            LocalDateTime expTime = redisData.getExpireTime();
            if(expTime.isAfter(LocalDateTime.now())){
                return r;
            }
            String lockKey = LOCK_SHOP_KEY + id;
            boolean isLock = tryLock(lockKey);
            if(isLock){
                CACHE_REBUILD_EXECUTOR.submit(()->{
                    try{
                        R newR = dbFallback.apply(id);
                        this.setWithLogicalExpire(key, newR, time, unit);
                    }catch(Exception e){
                        log.error("Error rebuilding cache for id {}: {}", id, e.getMessage());
                        throw new RuntimeException(e);
                    }finally{
                        unlock(lockKey);
                    }
                });
            }
            return r;
        }
    public <R, ID> R queryWithMutex(
        String keyPrefix, ID id, Class<R> type, Function<ID,R> dbFallback, Long time, TimeUnit unit){
        String key = keyPrefix + id;
        String json = stringRedisTemplate.opsForValue().get(key);
        if (!StringUtils.isBlank(json)) {
            return JSONUtil.toBean(json, type);
        }
        if (json != null) {
            return null;
        }
        String lockKey = LOCK_SHOP_KEY + id;
        R r = null;
        try{
            boolean isLock = tryLock(lockKey);
            if (!isLock) {
                Thread.sleep(50);
                return queryWithMutex(keyPrefix, id, type, dbFallback, time, unit);
            }
            r = dbFallback.apply(id);
            if (r == null) {
                stringRedisTemplate.opsForValue().set(key, "", CACHE_NULL_TTL, TimeUnit.MINUTES);
                return null;
            }
            this.set(key, r, time, unit);
        }catch (InterruptedException e) {
            log.error("Error acquiring lock for id {}: {}", id, e.getMessage());
            throw new RuntimeException(e);
        }finally{
            unlock(lockKey);
    }
    return r;
}
}
