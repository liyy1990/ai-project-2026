package com.agent.pojo.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @Author LiYuanYuan
 * @Description: TODO
 * @Version 1.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TypeCodeVo {
    private String typeCode;
    private String typeName;
    private String description;
}
