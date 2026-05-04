package com.ld.dianping.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ld.dianping.entity.Shop;
import com.ld.dianping.dto.Result;


public interface IShopService extends IService<Shop> {

    Result queryById(Long id);

    Result update(Shop shop);

    Result queryShopByType(Integer typeId, Integer current, Double x, Double y);
}
