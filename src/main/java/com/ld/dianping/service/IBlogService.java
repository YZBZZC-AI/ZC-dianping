package com.ld.dianping.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ld.dianping.dto.Result;
import com.ld.dianping.entity.Blog;


public interface IBlogService extends IService<Blog> {

    Result saveBlog(Blog blog);

    Result likeBlog(Long id);

    Result queryHotBlog(Integer current);

    Result queryBlogById(Long id);

    Result queryBlogLikes(Long id);

    Result queryBlogOfFollow(Long max, Integer offset);

}
