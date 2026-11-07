package com.finance.controller.rag;

import com.ai.enums.ErrorTypeEnum;
import com.ai.utils.BaseResponse;
import com.ai.utils.BusinessException;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.finance.aspect.FinanceLoggerRecord;
import com.finance.entity.AliEscFile;
import com.finance.service.FinanceKnowledgeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 金融知识库管理接口
 */
@Slf4j
@RestController
@RequestMapping("/finance/v1/knowledge")
@Tag(name = "FinanceKnowledgeController", description = "金融知识库管理")
public class FinanceKnowledgeController {

    @Autowired
    private FinanceKnowledgeService financeKnowledgeService;

    @Operation(summary = "上传文件", description = "上传并向量化金融知识库文件")
    @PostMapping(value = "/uploadFiles", headers = "content-type=multipart/form-data")
    @FinanceLoggerRecord(action = "知识库文件上传", agentName = "FinanceKnowledge")
    public BaseResponse<List<String>> uploadFiles(
            @Parameter(description = "上传的文件列表")
            @RequestParam("uploadFiles") List<MultipartFile> files,
            @Parameter(description = "分类：PRODUCT/REGULATION/LENDING，默认 PRODUCT")
            @RequestParam(value = "category", defaultValue = "PRODUCT") String category) {
        if (files == null || files.isEmpty()) {
            throw new BusinessException(ErrorTypeEnum.FILE_UPLOAD_ERROR, "上传文件为空");
        }
        List<String> names = financeKnowledgeService.uploadFiles(files, category);
        return new BaseResponse<>(ErrorTypeEnum.SUCCESS.getCode(), names, "上传成功");
    }

    @Operation(summary = "分页查询", description = "分页查询金融知识库文件")
    @PostMapping("/pageQuery")
    @FinanceLoggerRecord(action = "知识库分页查询", agentName = "FinanceKnowledge")
    public BaseResponse<IPage<AliEscFile>> pageQuery(
            @RequestParam(value = "pageNum", defaultValue = "1") Integer pageNum,
            @RequestParam(value = "pageSize", defaultValue = "10") Integer pageSize,
            @RequestParam(value = "fileName", required = false) String fileName,
            @RequestParam(value = "category", required = false) String category) {
        IPage<AliEscFile> page = financeKnowledgeService.pageQuery(pageNum, pageSize, fileName, category);
        return new BaseResponse<>(ErrorTypeEnum.SUCCESS.getCode(), page, "查询成功");
    }

    @Operation(summary = "删除文件", description = "删除知识库文件并清理向量库")
    @PostMapping("/delete")
    @FinanceLoggerRecord(action = "知识库文件删除", agentName = "FinanceKnowledge")
    public BaseResponse<Integer> delete(
            @RequestParam("ids") List<Integer> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new BusinessException(ErrorTypeEnum.PARAMS_ERROR, "ids 不能为空");
        }
        int count = financeKnowledgeService.deleteFiles(ids);
        if (count == 0) {
            throw new BusinessException(ErrorTypeEnum.DELETE_ERROR, "没有可删除的记录");
        }
        return new BaseResponse<>(ErrorTypeEnum.SUCCESS.getCode(), count, "删除成功，删除[" + count + "]个文件");
    }
}
