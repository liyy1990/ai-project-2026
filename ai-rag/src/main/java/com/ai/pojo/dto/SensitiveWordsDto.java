package com.ai.pojo.dto;

import lombok.*;

/**
 * @Author LiYuanYuan
 * @Description: 敏感词查询参数
 * @Version 1.0
 */
@ToString
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SensitiveWordsDto extends PageQueryDTO {

    /**
     * 主键id
     */
    private Integer id;

    /**
     * 敏感词内容
     */
    private String word;

    /**
     * 敏感词类别
     */
    private String type;

    /**
     * 敏感词状态（0：禁用，1：启用）
     */
    private String status;

}
