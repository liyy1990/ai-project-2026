package com.ai.pojo.dto;

import com.ai.pojo.dto.PageQueryDTO;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.*;

/**
 * @Author LiYuanYuan
 * @Description: TODO
 * @Version 1.0
 */

@ToString
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HotWordDTO extends PageQueryDTO{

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

}
