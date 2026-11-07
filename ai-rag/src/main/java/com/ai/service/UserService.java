package com.ai.service;

import com.ai.entity.User;
import com.ai.pojo.dto.UserDto;
import com.ai.pojo.resp.PageResponse;
import com.baomidou.mybatisplus.extension.service.IService;

import javax.security.auth.login.AccountLockedException;
import javax.security.auth.login.AccountNotFoundException;

/**
* @description 用户服务接口
*/
public interface UserService extends IService<User> {
    User login(String userName, String password);

    void saveUser(UserDto userDto);

    PageResponse pageQuery(UserDto userDto);

    void updateAccountStatus(Integer status, Integer id);

    void resetPassword(Integer id);

    void updateUser(UserDto userDto);

    void register(UserDto userDto);

    User getByUserName(String userName);
}
