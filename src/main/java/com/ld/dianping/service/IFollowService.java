package com.ld.dianping.service;


import com.baomidou.mybatisplus.extension.service.IService;
import com.ld.dianping.dto.Result;
import com.ld.dianping.entity.Follow;

public interface IFollowService extends IService<Follow> {

    Result follow(Long followUserId, Boolean isFollow);

    Result isFollow(Long followUserId);

    Result followCommons(Long id);
}
