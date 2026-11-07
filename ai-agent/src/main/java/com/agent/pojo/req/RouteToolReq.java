package com.agent.pojo.req;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class RouteToolReq {
    @NotBlank(message = "起点start不能为空")
    private String start;
    @NotBlank(message = "目的地dest不能为空")
    private String dest;
    @NotBlank(message = "出行方式mode不能为空")
    private String mode;
}