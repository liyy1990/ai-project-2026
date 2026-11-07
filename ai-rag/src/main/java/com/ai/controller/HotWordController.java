package com.ai.controller;

import com.ai.constant.ApplicationConstant;
import com.ai.enums.ErrorTypeEnum;
import com.ai.pojo.dto.HotWordDTO;
import com.ai.service.RedisService;
import com.ai.utils.BaseResponse;
import com.ai.utils.ResultUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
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

    // 清空数据
    @GetMapping("/clean")
    @Operation(summary = "clean", description = "清空数据")
    public BaseResponse<String> clean() {
        try {
            redisService.del(ApplicationConstant.HOT_WORD_CACHE);
        } catch (Exception e) {
            log.error("清空热门词缓存失败", e);
            return ResultUtils.error(ErrorTypeEnum.DELETE_ERROR, "清空失败");
        }
        return ResultUtils.success("清空成功");
    }

    @GetMapping("/getList")
    @Operation(summary = "getList", description = "获取热门词列表")
    public BaseResponse<List<HotWordDTO>> getList() {
        List<HotWordDTO> dataList = null;
        try {
            dataList = (List<HotWordDTO>) redisService.get(ApplicationConstant.HOT_WORD_CACHE, List.class);
            log.info("从 Redis 缓存中获取数据成功,数据量:{}",dataList != null ? dataList.size() : 0);
            return ResultUtils.success(dataList);
        } catch (Exception e) {
            log.error("Redis 缓存解析失败", e);
        }
        return ResultUtils.success(dataList);
    }

}
