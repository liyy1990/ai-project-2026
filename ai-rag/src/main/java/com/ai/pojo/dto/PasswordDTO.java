package com.ai.pojo.dto;

import lombok.Data;

/**
 * @Title: PasswordDTO
 * @Author LiYuanYuan
 * @description: 修改密码DTO
 */

@Data
public class PasswordDTO {
    private Integer id;
    private String oldPassword;
    private String newPassword;
    private String confirmPassword;
}
