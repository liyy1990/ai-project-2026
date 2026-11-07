package com.ai.mapper;

import com.ai.entity.User;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface UserMapper extends BaseMapper<User> {

    User queryByUserName(@Param("userName") String userName);

    int updateUser(User user);

    List<User> queryList(User user);

    int resetPassword(User user);
}
