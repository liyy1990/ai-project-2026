package com.ai.pojo.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @Author LiYuanYuan
 * @Description 登陆信息
 * @Version 1.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoginVo {
    private Integer id;

    private String userName;

    private String name;

    private String role;

    private String token;
}
