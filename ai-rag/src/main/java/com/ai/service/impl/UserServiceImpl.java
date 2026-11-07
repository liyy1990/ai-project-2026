package com.ai.service.impl;

import com.ai.aspect.interceptor.jwt.BaseContext;
import com.ai.constant.ApplicationConstant;
import com.ai.constant.MessageConstant;
import com.ai.entity.User;
import com.ai.mapper.UserMapper;
import com.ai.pojo.dto.UserDto;
import com.ai.pojo.resp.PageResponse;
import com.ai.service.UserService;
import com.ai.utils.BusinessException;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ai.enums.ErrorTypeEnum;
import com.ai.enums.StatusEnum;
import com.ai.enums.UserRoleEnum;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.DigestUtils;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * @author LiYuanYuan
 * @description: 用户服务实现类
 * version: 1.0.0
 */
@Service
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService{

    @Autowired
    private UserMapper userMapper;

    /**
     * 用户登陆
     * @param userName
     * @param password
     * @return
     */
    @Override
    public User login(String userName, String password) {

        User user = userMapper.queryByUserName(userName);
        if (user == null) {
            //账号不存在
            throw new BusinessException(ErrorTypeEnum.ERROR,MessageConstant.ACCOUNT_NOT_FOUND);
        }
        //密码加密验证
        password = DigestUtils.md5DigestAsHex(password.getBytes());
        if (!password.equals(user.getPassword())) {
            //密码错误
            throw new BusinessException(ErrorTypeEnum.ERROR,MessageConstant.PASSWORD_ERROR);
        }

        if (user.getStatus() == StatusEnum.DISABLE.getCode()) {
            //账号锁定
            throw new BusinessException(ErrorTypeEnum.ERROR,MessageConstant.ACCOUNT_LOCKED);
        }

        return user;
    }

    @Override
    public void saveUser(UserDto userDto) {
        User user = new User();
        //对象属性拷贝
        BeanUtils.copyProperties(userDto, user);
        user.setStatus(StatusEnum.ENABLE.getCode());
        //未指定角色时默认临时用户（只有管理员可指定角色）
        if (!StringUtils.hasText(user.getRole())) {
            user.setRole(UserRoleEnum.CASUAL.getCode());
        }
        //设置密码，默认密码ai1234
        user.setPassword(DigestUtils.md5DigestAsHex(ApplicationConstant.DEFAULT_PASSWORD.getBytes()));
        //设置当前记录创建人id和修改人id
        user.setCreateUser(BaseContext.getCurrentUserName());
        user.setUpdateUser(BaseContext.getCurrentUserName());

        userMapper.insert(user);
    }

    @Override
    public PageResponse pageQuery(UserDto userDto) {
        User user = new User();
        BeanUtils.copyProperties(userDto, user);
        //开始分页查询
        Page<User> userPageInfo = PageHelper.startPage(userDto.getPageNum()-1, userDto.getPageSize());
        List<User> userList = userMapper.queryList(user);

        long total = userPageInfo.getTotal();
        return new PageResponse(total, userList);
    }

    @Override
    public void updateAccountStatus(Integer status, Integer id) {
        User user = User.builder()
                .status(status)
                .id(id)
                .build();
        userMapper.updateUser(user);
    }

    @Override
    public void resetPassword(Integer id) {
        User user = new User();
        //1:正常 0:锁定
        user.setId(id);
        user.setPassword(DigestUtils.md5DigestAsHex(ApplicationConstant.DEFAULT_PASSWORD.getBytes()));
        userMapper.resetPassword(user);
    }

    @Override
    public void updateUser(UserDto userDto) {
        User user = new User();
        BeanUtils.copyProperties(userDto, user);
        user.setUpdateUser(BaseContext.getCurrentUserName());
        userMapper.updateUser(user);
    }

    @Override
    public void register(UserDto userDto) {
        User user = new User();
        BeanUtils.copyProperties(userDto, user);
        //1:正常 0:锁定
        user.setStatus(StatusEnum.ENABLE.getCode());
        //新注册用户一律为临时用户，需管理员授权后才能使用系统功能
        user.setRole(UserRoleEnum.CASUAL.getCode());
        //使用用户输入的密码
        user.setPassword(DigestUtils.md5DigestAsHex(user.getPassword().getBytes()));
        userMapper.insert(user);
    }

    @Override
    public User getByUserName(String userName) {
        User user = userMapper.queryByUserName(userName);
        if (user == null) {
            return null;
        }
        return user;
    }
}
