package com.agent.pojo.req;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class WeatherToolReq {
    @NotBlank(message = "地点location不能为空")
    private String location;
    @NotBlank(message = "日期date不能为空，格式yyyy-MM-dd")
    private String date;
}