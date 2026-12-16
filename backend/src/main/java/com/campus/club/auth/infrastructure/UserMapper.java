package com.campus.club.auth.infrastructure;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.club.auth.domain.User;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface UserMapper extends BaseMapper<User> {
}
