package com.finance.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 阿里云 ESC 文件表（金融模块复用）
 *
 * <p>金融知识库文件统一落库 ali_esc_file，通过 fileType 字段区分业务场景：
 * PRODUCT（金融产品）/ REGULATION（监管制度）/ LENDING（助贷业务）。</p>
 */
@Data
@TableName("ali_esc_file")
public class AliEscFile implements Serializable {

    @TableId(type = IdType.AUTO)
    private Integer id;

    /** 文件类型 / 业务场景：PRODUCT / REGULATION / LENDING */
    private String fileType;

    /** 文件名 */
    private String fileName;

    /** 文件路径 / 链接地址 */
    private String url;

    /** 该文件分割出的多段向量文本 ID（JSON 数组） */
    private String vectorIds;

    /** 版本号 */
    private String version;

    /** 金融分类详情（如具体产品名、法规名）—— 新增字段，需 DB 同步加 category_detail */
    private String categoryDetail;

    /** 分块数量 —— 新增字段，需 DB 同步加 chunk_count */
    private Integer chunkCount;

    /** 新增人（上传人） */
    private String createUser;

    /** 修改人 */
    private String updateUser;

    /** 创建时间 */
    private Date createTime;

    /** 更新时间 */
    private Date updateTime;
}
