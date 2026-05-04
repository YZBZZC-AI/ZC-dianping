package com.ld.dianping.service;

import com.ld.dianping.dto.Result;
import com.ld.dianping.entity.VoucherOrder;

public interface IVoucherOrderService {

    Result seckillVoucher(Long voucherId);

    void createVoucherOrder(VoucherOrder voucherOrder);

}
