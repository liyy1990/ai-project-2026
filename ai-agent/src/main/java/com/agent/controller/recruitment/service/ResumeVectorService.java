package com.agent.controller.recruitment.service;

import com.agent.common.enums.FileTypeEnum;
import com.agent.common.exception.BusinessException;
import com.agent.mapper.AliEscFileMapper;
import com.agent.pojo.entity.AliEscFile;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.milvus.client.MilvusServiceClient;
import io.milvus.grpc.QueryResults;
import io.milvus.param.R;
import io.milvus.param.dml.QueryParam;
import io.milvus.response.QueryResultsWrapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 简历向量库读取服务
 *
 * <p>招聘流程第一个节点（简历解析）不再依赖用户手工粘贴文本，而是由用户从
 * 「知识库-简历（file_type=02）」中手动选择一份已入库文件，这里负责：</p>
 * <ol>
 *   <li>列出已入库的简历文件（MySQL ali_esc_file，file_type=02）供前端选择</li>
 *   <li>按文件 ID 从其 vector_ids 定位 Milvus 中的全部 chunk，按原顺序拼接成完整简历文本</li>
 * </ol>
 */
@Slf4j
@Service
public class ResumeVectorService {

    /** Milvus 中 Spring AI 约定的字段名（主键为 doc_id，非 id） */
    private static final String MILVUS_ID_FIELD = "doc_id";
    private static final String MILVUS_CONTENT_FIELD = "content";

    private final AliEscFileMapper fileMapper;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final MilvusServiceClient milvusClient;
    private final String collectionName;

    public ResumeVectorService(AliEscFileMapper fileMapper,
                               MilvusServiceClient milvusClient,
                               @Value("${spring.ai.vectorstore.milvus.collectionName:vector_store}") String collectionName) {
        this.fileMapper = fileMapper;
        this.milvusClient = milvusClient;
        this.collectionName = collectionName;
    }

    /**
     * 查询可选的简历文件列表（file_type=02），按上传时间倒序
     */
    public List<Map<String, Object>> listResumeFiles() {
        List<AliEscFile> files = fileMapper.queryList(FileTypeEnum.resume_file.getCode());
        List<Map<String, Object>> result = new ArrayList<>(files.size());
        for (AliEscFile file : files) {
            Map<String, Object> item = new LinkedHashMap<>();
            // id 统一转字符串，避免前端精度丢失
            item.put("id", file.getId());
            item.put("fileName", file.getFileName());
            item.put("version", file.getVersion());
            item.put("createTime", file.getCreateTime());
            result.add(item);
        }
        return result;
    }

    /**
     * 按文件 ID 从向量库读取完整简历文本
     *
     * @param resumeFileId ali_esc_file 主键
     * @return 按原分块顺序拼接的简历全文
     */
    public String readResumeText(String fileId) {
        if (fileId == null || fileId.isBlank()) {
            throw new IllegalArgumentException("简历文件 ID 不能为空");
        }

        String fileType = FileTypeEnum.resume_file.getCode();
        AliEscFile file = fileMapper.selectFileById(Integer.valueOf(fileId));
        if (file == null) {
            throw new BusinessException("未找到简历文件 id=" + fileId);
        }
        String fileName = file.getFileName();
        String vectorIdsJson = file.getVectorIds();
        List<String> vectorIds = null;
        try {
            vectorIds = objectMapper.readValue(vectorIdsJson, new TypeReference<List<String>>() {});
        } catch (JsonProcessingException e) {
            throw new BusinessException("简历文件["+fileName+"]向量id格式错误");
        }
        if (vectorIds.isEmpty()) {
            throw new IllegalStateException("简历文件「" + fileName + "」未关联任何向量分块");
        }
        Map<String, String> contentById = queryChunks(vectorIds);
        StringBuilder resumeText = new StringBuilder();
        int hit = 0;
        for (String id : vectorIds) {
            String content = contentById.get(id);
            if (content != null && !content.isBlank()) {
                resumeText.append(content).append('\n');
                hit++;
            }
        }
        if (hit == 0) {
            throw new IllegalStateException("简历文件「" + fileName + "」在向量库中无内容，请重新上传后再试");
        }
        log.info("[简历向量库] 读取简历完成 fileId={} fileName={} 分块命中 {}/{} 字符数={}",
                fileId, fileName, hit, vectorIds.size(), resumeText.length());
        return resumeText.toString();
    }

    /**
     * 从向量库按主键批量拉取 chunk 内容（Spring AI 以 Document.id 作为 Milvus 主键写入）
     */
    private Map<String, String> queryChunks(List<String> vectorIds) {
        String expr = MILVUS_ID_FIELD + " in ["
                + vectorIds.stream().map(id -> "\"" + id + "\"")
                .reduce((a, b) -> a + "," + b).orElse("") + "]";
        QueryParam param = QueryParam.newBuilder()
                .withCollectionName(collectionName)
                .withExpr(expr)
                .withOutFields(List.of(MILVUS_ID_FIELD, MILVUS_CONTENT_FIELD))
                .withLimit((long) vectorIds.size())
                .build();

        R<QueryResults> response;
        try {
            response = milvusClient.query(param);
        } catch (Exception e) {
            throw new IllegalStateException("查询向量库失败: " + e.getMessage(), e);
        }
        if (response.getStatus() != R.Status.Success.getCode()) {
            throw new IllegalStateException("查询向量库失败: " + response.getMessage());
        }

        Map<String, String> contentById = new HashMap<>();
        QueryResultsWrapper wrapper = new QueryResultsWrapper(response.getData());
        for (QueryResultsWrapper.RowRecord record : wrapper.getRowRecords()) {
            Object id = record.get(MILVUS_ID_FIELD);
            Object content = record.get(MILVUS_CONTENT_FIELD);
            if (id != null && content != null) {
                contentById.put(String.valueOf(id), String.valueOf(content));
            }
        }
        return contentById;
    }
}
