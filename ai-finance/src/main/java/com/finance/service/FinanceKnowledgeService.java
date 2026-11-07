package com.finance.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.finance.entity.AliEscFile;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 金融知识库服务
 */
public interface FinanceKnowledgeService {

    /**
     * 上传并向量化文件
     *
     * @param files    文件列表
     * @param category 分类：PRODUCT / REGULATION / LENDING
     * @return 成功解析的文件名列表
     */
    List<String> uploadFiles(List<MultipartFile> files, String category);

    /**
     * 分页查询知识库文件
     */
    IPage<AliEscFile> pageQuery(Integer pageNum, Integer pageSize, String fileName, String category);

    /**
     * 删除文件（同时清理向量库）
     *
     * @return 实际删除条数
     */
    int deleteFiles(List<Integer> ids);
}
