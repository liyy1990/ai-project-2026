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

@TableName(value ="ai_sensitive_words_type")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SensitiveWordsType {
    /**
     * id
     */
    @TableId
    private Integer id;

    /**
     * 敏感词分类编码
     */
    private String typeCode;

    /**
     * 敏感词分类名称
     */
    private String typeName;

    /**
     * 创建人
     */
    private String createdUser;

    /**
     * 创建时间戳
     */
    private Date createdTime;

}
