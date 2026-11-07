package com.ai.controller;

import com.ai.aspect.LoggerRecord;
import com.ai.aspect.interceptor.jwt.BaseContext;
import com.ai.aspect.interceptor.jwt.JwtProperties;
import com.ai.constant.ApplicationConstant;
import com.ai.entity.User;
import com.ai.pojo.dto.PasswordDTO;
import com.ai.pojo.dto.UserDto;
import com.ai.pojo.resp.PageResponse;
import com.ai.pojo.vo.LoginVo;
import com.ai.service.UserService;
import com.ai.utils.BaseResponse;
import com.ai.utils.JwtUtil;
import com.ai.utils.ResultUtils;
import com.ai.enums.ErrorTypeEnum;
import com.ai.enums.UserRoleEnum;
import com.ai.utils.BusinessException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.DigestUtils;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

@Slf4j
@RestController
@RequestMapping(ApplicationConstant.API_VERSION + "/user")
@Tag(name="UserController",description = "用户管理")
public class UserController {

    @Autowired
    private UserService userService;
    @Autowired
    private JwtProperties jwtProperties;

    @LoggerRecord
    @PostMapping("/register")
    @Operation(summary = "/register", description = "用户注册")
    public BaseResponse register(@RequestBody UserDto userDto) {
        log.debug("注册：{}", userDto.toString());
        // 校验用户信息
        if (userDto == null || userDto.getUserName() == null) {
            throw new BusinessException(ErrorTypeEnum.PARAMS_ERROR);
        }
        userDto.setUserName(userDto.getUserName().trim());
        userDto.setName(userDto.getName() == null ? null : userDto.getName().trim());
        userDto.setEmail(userDto.getEmail() == null ? null : userDto.getEmail().trim());
        // 用户名只能由英文字母和数字组成
        if (!userDto.getUserName().matches("^[A-Za-z0-9]+$")) {
            throw new BusinessException(ErrorTypeEnum.PARAMS_ERROR, "用户名只能由英文字母和数字组成，不能包含特殊字符");
        }
        // 密码必填，且只能由英文字母和数字组成
        if (!StringUtils.hasText(userDto.getPassword()) || !userDto.getPassword().matches("^[A-Za-z0-9]+$")) {
            throw new BusinessException(ErrorTypeEnum.PARAMS_ERROR, "密码只能由英文字母和数字组成，不能包含特殊字符");
        }
        if (userDto.getPassword().length() < 6) {
            throw new BusinessException(ErrorTypeEnum.PARAMS_ERROR, "密码长度不能少于6位");
        }
        // 姓名必填，只能是汉字、英文字母、数字组合
        if (!StringUtils.hasText(userDto.getName()) || !userDto.getName().matches("^[\\u4e00-\\u9fa5A-Za-z0-9]+$")) {
            throw new BusinessException(ErrorTypeEnum.PARAMS_ERROR, "姓名必须填写，且只能包含汉字、英文字母和数字");
        }
        User existingUser = userService.getByUserName(userDto.getUserName());
        // 校验用户名是否已注册
        if (existingUser != null) {
            throw new BusinessException(ErrorTypeEnum.ERROR,"用户名已注册！");
        }
        userService.register(userDto);
        return ResultUtils.success(null);
    }
    @LoggerRecord
    @PostMapping("/login")
    @Operation(summary = "/login", description = "用户登录")
    public BaseResponse login(@RequestParam(value = "userName",defaultValue = "admin") String userName,
                              @RequestParam(value = "password",defaultValue = "ai1234") String password) {
        log.debug("登录：{}", userName+":"+password);
        User user = userService.login(userName, password);
        Map<String, Object> claims = new HashMap<>();
        claims.put(ApplicationConstant.USER_NAME, user.getUserName());
        // 角色写入令牌，供各服务做权限隔离
        claims.put(ApplicationConstant.ROLE, UserRoleEnum.of(user.getRole()).getCode());
        // 生成jwt令牌
        String token = JwtUtil.createJWT(jwtProperties.getSecretKey(),jwtProperties.getExpirationTime(),claims);
        // 设置当前登陆用户
        LoginVo loginVo = LoginVo.builder()
                .token(token)
                .userName(userName)
                .name(user.getName())
                .role(UserRoleEnum.of(user.getRole()).getCode())
                .id(user.getId())
                .build();
        return ResultUtils.success(loginVo);
    }
    @LoggerRecord
    @PostMapping("/updatePassword")
    @Operation(summary = "updatePassword",description = "修改密码")
    public BaseResponse updatePassword(@RequestBody PasswordDTO passwordDTO) {
        log.info("修改密码：{}", passwordDTO.toString());
        if (!passwordDTO.getNewPassword().equals(passwordDTO.getConfirmPassword())) {
            throw new BusinessException(ErrorTypeEnum.ERROR,"两次输入密码不一致！！");
        }
        User user = userService.getById(passwordDTO.getId());
        String pwd = DigestUtils.md5DigestAsHex(passwordDTO.getOldPassword().getBytes());
        if (!user.getPassword().equals(pwd)) {
            throw new BusinessException(ErrorTypeEnum.ERROR,"原密码错误！！");
        }
        user.setPassword(DigestUtils.md5DigestAsHex(passwordDTO.getNewPassword().getBytes()));
        userService.updateById(user);
        return ResultUtils.success("修改密码成功");
    }

    @PostMapping("/logout")
    @Operation(summary = "logout",description = "退出登录")
    public BaseResponse<String> logout() {
        return ResultUtils.success("退出登录成功");
    }


    @PostMapping("/pageList")
    @Operation(summary = "pageList",description = "用户列表")
    public BaseResponse page(UserDto userDto){
        log.info("用户列表查询入参：{}", userDto);
        PageResponse response = userService.pageQuery(userDto);
        return ResultUtils.success(response);
    }

    @LoggerRecord
    @PostMapping("/addUser")
    @Operation(summary = "addUser",description = "新增用户")
    public BaseResponse save(@RequestBody UserDto userDto){
        log.info("新增员工：{}",userDto);
        // 只有管理员可以指定新用户角色，其他人新增一律为临时用户
        if (!UserRoleEnum.isAdmin(BaseContext.getCurrentRole())) {
            userDto.setRole(UserRoleEnum.CASUAL.getCode());
        }
        userService.saveUser(userDto);
        return ResultUtils.success("新增成功");
    }
    @LoggerRecord
    @PostMapping("/updateUser")
    @Operation(summary = "updateUser",description = "编辑用户信息")
    public BaseResponse update(@RequestBody UserDto userDto){
        log.info("编辑员工信息：{}", userDto);
        // 只有管理员可以修改用户角色
        User existing = userService.getById(userDto.getId());
        if (existing != null
                && StringUtils.hasText(userDto.getRole())
                && !Objects.equals(UserRoleEnum.of(userDto.getRole()).getCode(),
                        UserRoleEnum.of(existing.getRole()).getCode())
                && !UserRoleEnum.isAdmin(BaseContext.getCurrentRole())) {
            throw new BusinessException(ErrorTypeEnum.FORBIDDEN_ERROR, "仅管理员可修改用户角色");
        }
        userService.updateUser(userDto);
        return ResultUtils.success("编辑成功");
    }
    @LoggerRecord
    @PostMapping("/updateStatus")
    @Operation(summary = "accountStatus",description = "修改用户账号状态")
    public BaseResponse accountStatus(@RequestParam(value = "status") Integer status,
                                    @RequestParam(value = "id") Integer id){
        log.info("修改员工账号状态：{},{}",status,id);
        userService.updateAccountStatus(status,id);
        return ResultUtils.success("修改成功");
    }
    @LoggerRecord
    @PostMapping("/resetPassword")
    @Operation(summary = "resetPassword",description = "重置用户密码")
    public BaseResponse resetPassword(@RequestParam(value = "id") Integer id){
        userService.resetPassword(id);
        return ResultUtils.success("重置密码成功");
    }




}
