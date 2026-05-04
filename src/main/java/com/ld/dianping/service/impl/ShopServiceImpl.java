package com.ld.dianping.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ld.dianping.dto.Result;
import com.ld.dianping.entity.Shop;
import com.ld.dianping.mapper.ShopMapper;
import com.ld.dianping.service.IShopService;
import com.ld.dianping.utils.CacheClient;

import org.springframework.data.geo.GeoResults;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.data.geo.GeoResult;
import jakarta.annotation.Resource;
import java.util.concurrent.TimeUnit;
import org.springframework.data.geo.Distance;
import static com.ld.dianping.utils.RedisConstants.CACHE_SHOP_KEY;
import static com.ld.dianping.utils.RedisConstants.CACHE_SHOP_TTL;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ld.dianping.utils.SystemConstants;

import cn.hutool.core.util.StrUtil;

import static com.ld.dianping.utils.RedisConstants.SHOP_GEO_KEY;
import org.springframework.data.redis.connection.RedisGeoCommands;
import org.springframework.data.redis.domain.geo.GeoReference;
@Service
public class ShopServiceImpl extends ServiceImpl<ShopMapper, Shop> implements IShopService {
    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Resource
    private CacheClient cacheClient;

    @Override
    public Result queryById(Long id) {
       Shop shop =cacheClient.queryWithPassThrough(CACHE_SHOP_KEY, id, Shop.class,this::getById, CACHE_SHOP_TTL, TimeUnit.MINUTES);
       if(shop == null){
              return Result.fail("店铺不存在");
       }
       return Result.ok(shop);
    }

    @Override
    @Transactional
    public Result update(Shop shop) {
           Long id = shop.getId();
           String key = CACHE_SHOP_KEY + id;
           if(id == null){
               return Result.fail("店铺不存在");
           }
           stringRedisTemplate.delete(key);
             try{
            Thread.sleep(200);
        }catch(InterruptedException e){
            Thread.currentThread().interrupt();
            log.error("延迟双删休眠被中断", e);
        }
        stringRedisTemplate.delete(key);
        return Result.ok();
    }

    @Override
    public Result queryShopByType(Integer typeId, Integer current, Double x, Double y) {
           if(x == null || y == null){
               Page<Shop> page = query()
                                 .eq("type_id", typeId)
                                 .page(new Page<>(current, SystemConstants.DEFAULT_PAGE_SIZE));
                return Result.ok(page.getRecords());
           }
        int from = (current - 1) * SystemConstants.DEFAULT_PAGE_SIZE;
        int end = current * SystemConstants.DEFAULT_PAGE_SIZE;
        String key = SHOP_GEO_KEY + typeId;
        GeoResults<RedisGeoCommands.GeoLocation<String>> results = stringRedisTemplate.opsForGeo()
                .search(key, GeoReference.fromCoordinate(x, y), 
                new Distance(5000), RedisGeoCommands.GeoSearchCommandArgs
                .newGeoSearchArgs().includeDistance().limit(end));
        if(results == null){
            return Result.ok(Collections.emptyList());
        }
        List<GeoResult<RedisGeoCommands.GeoLocation<String>>> list = results.getContent();
        if(list.size() <= from){
            return Result.ok(Collections.emptyList());
        }
        List<Long> ids = new ArrayList<>(list.size());
        Map<String, Distance> distanceMap = new HashMap<>(list.size());
        list.stream().skip(from).forEach(result -> {
            String shopIdStr = result.getContent().getName();
            ids.add(Long.valueOf(shopIdStr));
            distanceMap.put(shopIdStr, result.getDistance());
        });
        String idStr = StrUtil.join(",", ids);
        List<Shop> shops = query().in("id", ids).last("ORDER BY FIELD(id," + idStr + ")").list();
        for (Shop shop : shops) {
            shop.setDistance(distanceMap.get(shop.getId().toString()).getValue());
        }
        return Result.ok(shops);
    }

 

}
