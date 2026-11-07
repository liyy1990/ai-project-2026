package com.agent.pojo.entity;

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
@TableName(value ="ali_esc_file")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AliEscFile {

    /**
     * 主键id
     */
    @TableId
    private Integer id;


    private String fileType;

    /**
     * 文件名
     */
    private String fileName;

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


    /**
     * 新增人
     */
    private String createUser;
    /**
     * 修改人
     */
    private String updateUser;

    /**
     * 创建时间
     */
    private Date createTime;

    /**
     * 更新时间
     */
    private Date updateTime;


}
