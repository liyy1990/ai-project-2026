package com.ai.pojo.dto;

import com.ai.pojo.dto.PageQueryDTO;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.*;

import java.util.Date;

/**
 * @Author LiYuanYuan
 * @Description: 阿里云ESC文件查询参数
 * @Version 1.0
 */
@ToString
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AliEscFileDto extends PageQueryDTO {

    /**
     * 主键id
     */
    @TableId
    private Integer id;

    /**
     * 文件名
     */
    private String fileName;

    /**
     * 文件类型（00-知识库，01-简历，见 FileTypeEnum）
     */
    private String fileType;

    /**
     * 链接地址
     */
    private String url;

    /**
     * 该文件分割出的多段向量文本ID
     */
    private String vectorIds;

    /**
     * 版本号
     */
    private String version;

}
