package com.ai.controller.rag;

import com.ai.aspect.interceptor.jwt.BaseContext;
import com.ai.constant.ApplicationConstant;
import com.ai.entity.AliEscFile;
import com.ai.enums.ErrorTypeEnum;
import com.ai.pojo.dto.AliEscFileDto;
import com.ai.service.AliEscFileService;
import com.ai.utils.AliyunEscUtil;
import com.ai.utils.BaseResponse;
import com.ai.utils.BusinessException;
import com.ai.utils.ResultUtils;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.util.DateUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.tika.TikaDocumentReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.Resource;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * @Author LiYuanYuan
 * @Description: 知识库管理接口
 * @Version 1.0
 */
@Slf4j
@RestController
@RequestMapping(ApplicationConstant.API_VERSION + "/knowledge")
@Tag(name = "KnowledgeController", description = "知识库管理接口")
public class KnowledgeController {
    @Autowired
    private AliyunEscUtil aliyunEscUtil;
    @Autowired
    @Qualifier("fixedSizeSplitter")
    private TokenTextSplitter tokenTextSplitter;
    @Autowired
    private VectorStore vectorStore;
    @Autowired
    private AliEscFileService aliEscFileService;

    /**
     * 上传文件
     * @param files
     */
    @Operation(summary = "uploadFiles", description = "上传文件接口")
    @PostMapping(value = "uploadFiles", headers = "content-type=multipart/form-data")
    public BaseResponse uploadFiles(@RequestParam("uploadFiles") List<MultipartFile> files,String fileType) {
        if (files.isEmpty()) {
            throw new BusinessException(ErrorTypeEnum.FILE_UPLOAD_ERROR,"上传文件为空");
        }
        List<String> fileNameList = new ArrayList<>();
        try {
            for (MultipartFile file : files) {
                String filename = file.getOriginalFilename();
                Integer count =  aliEscFileService.selectCountByFileName(filename);
                String fileVersion = "v" + (count+1);
                // 上传文件到ECS
                String remoteFilePath = aliyunEscUtil.uploadToEcs(file);
                log.info("上传文件成功，文件路径：{}", remoteFilePath);

                // 向量化文件
                Resource resource = file.getResource();
                TikaDocumentReader reader = new TikaDocumentReader(resource);
                List<Document> documents = reader.read();
                for (Document document : documents) {
                    Map<String, Object> metadata = document.getMetadata();
                    metadata.put("version", fileVersion);
                    metadata.put("currDate", DateUtils.format(new Date()));
                    metadata.put("fileType", fileType);
                    metadata.put("fileName", filename);
                }
                // 分块 文档
                List<Document> chunks = tokenTextSplitter.apply(documents);

                // 向量化文件（DashScope Embedding API 单次上限 10 条，必须分批）
                batchAddToVectorStore(chunks, 10);

                fileNameList.add(filename);
                // 保存文件信息到数据库
                AliEscFile aliEscFile = AliEscFile.builder()
                        .fileType(fileType)
                        .fileName(filename)
                        .url(remoteFilePath)
                        .vectorIds(JSON.toJSONString(chunks.stream().map(Document::getId).collect(Collectors.toList())))
                        .version(fileVersion)
                        .createUser(BaseContext.getCurrentUserName())
                        .updateUser(BaseContext.getCurrentUserName())
                        .build();
                aliEscFileService.save(aliEscFile);
            }
        }catch (IOException e) {
            log.error("上传文件到ECS失败",e);
            throw new BusinessException(ErrorTypeEnum.FILE_UPLOAD_ERROR, "上传到ECS失败: " + e.getMessage());
        }catch (Exception e) {
            log.error("文件上传或向量化失败",e);
            throw new BusinessException(ErrorTypeEnum.FILE_VECTORIZE_ERROR, "文件处理失败: " + e.getMessage());
        }
        return ResultUtils.success(fileNameList,"上传文件成功");
    }
    /**
     * 分批向量化并写入向量库
     */
    private void batchAddToVectorStore(List<Document> chunks, int batchSize) {
        if (chunks == null || chunks.isEmpty()) {
            return;
        }
        int size = chunks.size();
        for (int i = 0; i < size; i += batchSize) {
            List<Document> batch = chunks.subList(i, Math.min(i + batchSize, size));
            vectorStore.add(batch);
            log.debug("向量化批次 {}/{}, 本批 {} 条", i / batchSize + 1,
                    (size + batchSize - 1) / batchSize, batch.size());
        }
    }

    @Operation(summary = "pageQuery",description = "文件查询")
    @PostMapping("/pageQuery")
    public BaseResponse pageQuery(@RequestBody AliEscFileDto dto){
        if(dto.getPageNum() <=0 || dto.getPageSize() <= 0){
            return ResultUtils.error(ErrorTypeEnum.PARAMS_ERROR);
        }
        return ResultUtils.success(aliEscFileService.pageQuery(dto));
    }

    @Operation(summary = "delete",description = "文件删除")
    @PostMapping("/delete")
    public BaseResponse deleteFiles(@RequestParam List<Integer> ids){
        Integer count = aliEscFileService.removeFiles(ids);
        if (count == 0) {
            throw new BusinessException(ErrorTypeEnum.DELETE_ERROR,"删除文件失败");
        }
        return ResultUtils.success(count,"删除成功，删除["+count+"]个文件");
    }


    @Operation(summary = "download",description = "文件下载")
    @PostMapping("/download")
    public BaseResponse downloadFiles(@RequestParam List<Long> ids){
        aliEscFileService.downloadFiles(ids);
        return ResultUtils.success("下载成功");
    }


}
