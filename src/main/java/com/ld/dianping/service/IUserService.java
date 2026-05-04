package com.ld.dianping.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ld.dianping.dto.LoginFormDTO;
import com.ld.dianping.dto.Result;
import com.ld.dianping.entity.User;

import jakarta.servlet.http.HttpSession;


public interface IUserService extends IService<User> {



    Result login(LoginFormDTO loginForm, HttpSession session);

    Result sedCode(String phone, HttpSession session);

    Result sign();

    Result signCount();
}
