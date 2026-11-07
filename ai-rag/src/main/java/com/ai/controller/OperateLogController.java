package com.ai.controller;

import com.ai.constant.ApplicationConstant;
import com.ai.enums.ErrorTypeEnum;
import com.ai.pojo.dto.OperateLogDto;
import com.ai.pojo.resp.PageResponse;
import com.ai.service.OperateLogService;
import com.ai.utils.BaseResponse;
import com.ai.utils.BusinessException;
import com.ai.utils.ResultUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

/**
 * @Author LiYuanYuan
 * @Description: 操作日志管理接口
 * @Version 1.0
 */
@Slf4j
@RestController
@RequestMapping(ApplicationConstant.API_VERSION + "/operateLog")
@Tag(name="OperateLogController",description = "操作日志管理")
public class OperateLogController {

    @Autowired
    private OperateLogService logService;

    @PostMapping("/pageList")
    @Operation(summary = "操作日志列表",description = "根据查询条件分页查询操作日志列表")
    public BaseResponse page(@RequestBody OperateLogDto dto){
        log.debug("[操作日志列表]入参：{}", dto);
        PageResponse pageResponse = logService.pageQuery(dto);
        return ResultUtils.success(pageResponse);
    }
    @PostMapping("/batchDelete")
    @Operation(summary = "批量删除操作日志",description = "根据操作日志ID列表批量删除操作日志")
    public BaseResponse batchDelete(@RequestParam(value = "ids") Long[] ids) {
        if (ids == null || ids.length == 0) {
            throw new BusinessException(ErrorTypeEnum.ERROR, "请选择要删除的操作日志");
        }
        boolean result = logService.removeByIds(ids);
        if (result) {
            return ResultUtils.success("删除成功");
        } else {
            throw new BusinessException(ErrorTypeEnum.ERROR, "删除失败");
        }
    }
}
