package com.ai.controller;

import com.ai.constant.ApplicationConstant;
import com.ai.pojo.dto.HotWordDTO;
import com.ai.service.HotWordService;
import com.ai.service.RedisService;
import com.ai.utils.BaseResponse;
import com.ai.utils.ResultUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * @Author LiYuanYuan
 * @Description: 热门词分析接口
 * @Version 1.0
 */
@Slf4j
@RestController
@RequestMapping(ApplicationConstant.API_VERSION + "/hotWord")
@Tag(name = "HotWordController", description = "热门词管理接口")
public class HotWordController {

    @Autowired
    private RedisService redisService;

    @Autowired
    private HotWordService hotWordService;

    /**
     * 实时累加热词（供 ai-rag 内部及 ai-agent / ai-finance 调用）
     */
    @PostMapping("/accumulate")
    @Operation(summary = "accumulate", description = "实时累加热词")
    public BaseResponse<String> accumulate(@RequestParam("message") String message,
                                           @RequestParam(value = "businessType", defaultValue = "RAG") String businessType) {
        hotWordService.accumulate(message, businessType);
        return ResultUtils.success("ok");
    }

    // 清空数据
    @GetMapping("/clean")
    @Operation(summary = "clean", description = "清空数据")
    public BaseResponse<String> clean() {
        try {
            hotWordService.clean();
        } catch (Exception e) {
            log.error("清空热门词缓存失败", e);
            return ResultUtils.error(com.ai.enums.ErrorTypeEnum.DELETE_ERROR, "清空失败");
        }
        return ResultUtils.success("清空成功");
    }

    @GetMapping("/getList")
    @Operation(summary = "getList", description = "获取热门词列表")
    public BaseResponse<List<HotWordDTO>> getList() {
        List<HotWordDTO> dataList = hotWordService.getTopN(20);
        log.info("获取热门词列表成功,数据量:{}", dataList.size());
        return ResultUtils.success(dataList);
    }

}
