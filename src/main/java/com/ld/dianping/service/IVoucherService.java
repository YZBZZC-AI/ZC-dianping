package com.ld.dianping.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ld.dianping.entity.Voucher;
import com.ld.dianping.dto.Result;


public interface IVoucherService extends IService<Voucher> {

    Result queryVoucherOfShop(Long shopId);

    void addSeckillVoucher(Voucher voucher);
}
