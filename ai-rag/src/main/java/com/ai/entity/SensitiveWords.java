package com.ai.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;

/**
 * @Author LiYuanYuan
 * @Description: TODO
 * @Version 1.0
 */

@TableName(value ="ai_sensitive_words")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SensitiveWords {
    /**
     * id
     */
    @TableId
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
     * 敏感词状态
     * 0：禁用
     * 1：启用
     */
    private String status;

    /**
     * 创建人
     */
    private String createdUser;

    /**
     * 更新人
     */
    private String updatedUser;

    /**
     * 创建时间戳
     */
    private Date createdTime;

    /**
     * 更新时间戳
     */
    private Date updatedTime;

}
