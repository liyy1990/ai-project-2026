package com.finance.service.impl;

import com.alibaba.fastjson.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.finance.entity.AliEscFile;
import com.finance.infrastructure.interceptor.UserContextHolder;
import com.finance.mapper.AliEscFileMapper;
import com.finance.service.FinanceKnowledgeService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.tika.TikaDocumentReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 金融知识库服务实现
 * <p>
 * Tika 解析 → TokenTextSplitter 分块 → 分批写入 VectorStore（DashScope 单次 10 条上限）→ 持久化 ali_esc_file。
 * 通过 fileType 字段区分业务场景：PRODUCT / REGULATION / LENDING。
 */
@Slf4j
@Service
public class FinanceKnowledgeServiceImpl implements FinanceKnowledgeService {

    /** DashScope Embedding API 单次上限 */
    private static final int EMBEDDING_BATCH_SIZE = 10;

    private final TokenTextSplitter tokenTextSplitter;
    private final VectorStore vectorStore;
    private final AliEscFileMapper mapper;

    @Autowired
    public FinanceKnowledgeServiceImpl(
            @Autowired(required = false) @Qualifier("fixedSizeSplitter") TokenTextSplitter fixedSizeSplitter,
            VectorStore vectorStore,
            AliEscFileMapper mapper) {
        this.tokenTextSplitter = fixedSizeSplitter != null
                ? fixedSizeSplitter
                : TokenTextSplitter.builder().build();
        this.vectorStore = vectorStore;
        this.mapper = mapper;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<String> uploadFiles(List<MultipartFile> files, String category) {
        String uploadUser = UserContextHolder.getCurrentUserName();
        if (uploadUser == null || uploadUser.isBlank()) uploadUser = "system";
        String effectiveCategory = (category == null || category.isBlank()) ? "PRODUCT" : category;

        String finalUploadUser = uploadUser;
        String finalCategory = effectiveCategory;
        return files.stream()
                .map(file -> processOneFile(file, finalCategory, finalUploadUser))
                .collect(Collectors.toList());
    }

    private String processOneFile(MultipartFile file, String category, String uploadUser) {
        String fileName = file.getOriginalFilename();
        log.info("[ai-finance] 开始处理文件 {}，category(fileType)={}", fileName, category);

        try {
            Resource resource = file.getResource();
            TikaDocumentReader reader = new TikaDocumentReader(resource);
            List<Document> documents = reader.read();

            // 给所有 Document metadata 补充金融分类 & 来源
            for (Document doc : documents) {
                Map<String, Object> meta = doc.getMetadata();
                meta.put("category", category);
                meta.put("fileName", fileName);
                meta.put("source", "finance_knowledge");
            }

            List<Document> chunks = tokenTextSplitter.apply(documents);
            log.info("[ai-finance] 文件 {} 分块数：{}", fileName, chunks.size());

            // 分批写入向量库（DashScope Embedding 单次上限 10 条）
            batchAddToVectorStore(chunks);

            // 保存 DB 记录到 ali_esc_file
            List<String> vectorIds = chunks.stream().map(Document::getId).collect(Collectors.toList());
            AliEscFile entity = new AliEscFile();
            entity.setFileType(category);          // 业务场景区分
            entity.setFileName(fileName);
            entity.setUrl(fileName);                // 文件路径
            entity.setVectorIds(JSON.toJSONString(vectorIds));
            entity.setChunkCount(chunks.size());    // 分块数
            entity.setCreateUser(uploadUser);       // 上传人
            entity.setCreateTime(new Date());
            mapper.insert(entity);

            log.info("[ai-finance] 文件 {} 处理完成，dbId={}, chunks={}", fileName, entity.getId(), chunks.size());
            return fileName;
        } catch (Exception e) {
            log.error("[ai-finance] 处理文件 {} 失败", fileName, e);
            throw new RuntimeException("文件处理失败: " + fileName + " - " + e.getMessage(), e);
        }
    }

    private void batchAddToVectorStore(List<Document> chunks) {
        if (chunks == null || chunks.isEmpty()) return;
        int total = chunks.size();
        for (int i = 0; i < total; i += EMBEDDING_BATCH_SIZE) {
            List<Document> batch = chunks.subList(i, Math.min(i + EMBEDDING_BATCH_SIZE, total));
            vectorStore.add(batch);
            log.debug("[ai-finance] 向量化批次 {}/{}，本批 {} 条",
                    i / EMBEDDING_BATCH_SIZE + 1,
                    (total + EMBEDDING_BATCH_SIZE - 1) / EMBEDDING_BATCH_SIZE,
                    batch.size());
        }
    }

    @Override
    public IPage<AliEscFile> pageQuery(Integer pageNum, Integer pageSize, String fileName, String category) {
        int pn = pageNum == null || pageNum <= 0 ? 1 : pageNum;
        int ps = pageSize == null || pageSize <= 0 ? 10 : pageSize;

        LambdaQueryWrapper<AliEscFile> wrapper = new LambdaQueryWrapper<>();
        if (fileName != null && !fileName.isBlank()) {
            wrapper.like(AliEscFile::getFileName, fileName);
        }
        if (category != null && !category.isBlank()) {
            wrapper.eq(AliEscFile::getFileType, category);
        }
        wrapper.orderByDesc(AliEscFile::getCreateTime);

        return mapper.selectPage(new Page<>(pn, ps), wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteFiles(List<Integer> ids) {
        if (ids == null || ids.isEmpty()) return 0;

        List<AliEscFile> files = mapper.selectBatchIds(ids);
        for (AliEscFile f : files) {
            try {
                if (f.getVectorIds() != null && !f.getVectorIds().isBlank()) {
                    List<String> vectorIds = JSON.parseArray(f.getVectorIds(), String.class);
                    if (vectorIds != null && !vectorIds.isEmpty()) {
                        vectorStore.delete(new ArrayList<>(vectorIds));
                        log.info("[ai-finance] 已删除向量 {} 个，fileId={}", vectorIds.size(), f.getId());
                    }
                }
            } catch (Exception e) {
                log.warn("[ai-finance] 清理向量失败（继续删 DB），fileId={}: {}", f.getId(), e.getMessage());
            }
        }

        return mapper.deleteBatchIds(ids);
    }
}
