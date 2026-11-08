package com.ai.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;

/**
 * 热门词
 */
@TableName(value = "ai_hot_word")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HotWord {
    /**
     * id
     */
    @TableId
    private Integer id;

    /**
     * 分词
     */
    private String word;

    /**
     * 出现频次
     */
    private Integer countNum;

    /**
     * 业务类型
     */
    private String businessType;

    /**
     * 创建时间
     */
    private Date createTime;

    /**
     * 更新时间
     */
    private Date updateTime;
}
