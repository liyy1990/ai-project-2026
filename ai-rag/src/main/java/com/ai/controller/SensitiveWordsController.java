package com.ai.controller;

import com.ai.aspect.interceptor.jwt.BaseContext;
import com.ai.constant.ApplicationConstant;
import com.ai.entity.SensitiveWords;
import com.ai.entity.SensitiveWordsType;
import com.ai.enums.ErrorTypeEnum;
import com.ai.enums.StatusEnum;
import com.ai.pojo.dto.SensitiveWordsDto;
import com.ai.pojo.resp.PageResponse;
import com.ai.service.SensitiveWordsService;
import com.ai.service.SensitiveWordsTypeService;
import com.ai.utils.BaseResponse;
import com.ai.utils.ResultUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * @Author LiYuanYuan
 * @Description: 敏感词管理
 * @Version 1.0
 */

@Slf4j
@RestController
@RequestMapping(ApplicationConstant.API_VERSION + "/sensitiveWords")
@Tag(name = "SensitiveWordsController", description = "敏感词管理接口")
public class SensitiveWordsController {

    @Autowired
    private SensitiveWordsService sensitiveWordsService;


    @Autowired
    private SensitiveWordsTypeService sensitiveWordsTypeService;

    @Operation(summary = "分页查询敏感词")
    @PostMapping("/pageQuery")
    public BaseResponse getSensitiveWordPage(@RequestBody SensitiveWordsDto dto) {
        PageResponse response = sensitiveWordsService.pageQuery(dto);
        return ResultUtils.success(response);
    }

    @Operation(summary = "新增敏感词", description = "新增敏感词")
    @PostMapping("/addSensitiveWord")
    public BaseResponse addSensitiveWord(@RequestBody SensitiveWords sensitiveWords) {
        log.info("新增敏感词：{}", sensitiveWords);
        sensitiveWords.setStatus(StatusEnum.ENABLE.getCode() + "");
        sensitiveWords.setCreatedUser(BaseContext.getCurrentUserName());
        sensitiveWords.setUpdatedUser(BaseContext.getCurrentUserName());
        boolean save = sensitiveWordsService.addSensitiveWords(sensitiveWords);
        if (save){
            return ResultUtils.success(true);
        }
        return ResultUtils.error(ErrorTypeEnum.ERROR,"新增失败");
    }

    @Operation(summary = "删除敏感词")
    @PostMapping("/deleteSensitiveWord")
    public boolean deleteSensitiveWord(@RequestParam("id") Integer id) {
        return sensitiveWordsService.removeById(id);
    }

    @Operation(summary = "批量删除敏感词")
    @PostMapping("/batchDeleteSensitiveWords")
    public BaseResponse batchDeleteSensitiveWords(@RequestParam("ids") List<Integer> ids) {
        boolean b = sensitiveWordsService.removeByIds(ids);
        if (b){
            return ResultUtils.success("删除成功");
        }
        return ResultUtils.error(ErrorTypeEnum.ERROR,"删除失败");
    }

    @Operation(summary = "更新敏感词")
    @PostMapping("/updateSensitiveWord")
    public boolean updateSensitiveWord(@RequestBody SensitiveWords sensitiveWords) {
        sensitiveWords.setUpdatedUser(BaseContext.getCurrentUserName());
        return sensitiveWordsService.updateSensitiveWords(sensitiveWords);
    }

    @Operation(summary = "查询所有敏感词")
    @GetMapping("/getAllSensitiveWords")
    public List<SensitiveWords> getAllSensitiveWords() {
        return sensitiveWordsService.list();
    }


    /* 敏感词分类 */

    @Operation(summary = "新增敏感词分类")
    @PostMapping("/addType")
    public BaseResponse addSensitiveWordsType(@RequestBody SensitiveWordsType wordsType) {
        log.info("新增敏感词分类：{}", wordsType);
        wordsType.setCreatedUser(BaseContext.getCurrentUserName());
        boolean save = sensitiveWordsTypeService.addSensitiveWordsType(wordsType);
        if (save){
            return ResultUtils.success(true);
        }
        return ResultUtils.error(ErrorTypeEnum.ERROR,"新增失败");
    }

    @Operation(summary = "删除敏感词分类")
    @PostMapping("/deleteType")
    public BaseResponse deleteSensitiveWordsType(@RequestParam("id") Integer id) {
        boolean b = sensitiveWordsTypeService.removeById(id);
        if (b){
            return ResultUtils.success("删除成功");
        }
        return ResultUtils.error(ErrorTypeEnum.ERROR,"删除失败");
    }

    @Operation(summary = "查询所有敏感词分类")
    @GetMapping("/getAllType")
    public List<SensitiveWordsType> getAllSensitiveWordsType() {
        return sensitiveWordsTypeService.listAll();
    }



}
