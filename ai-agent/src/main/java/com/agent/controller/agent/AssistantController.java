package com.agent.controller.agent;

import com.agent.common.constant.ApplicationConstant;
import com.agent.common.enums.AgentToolEnum;
import com.agent.pojo.vo.TypeCodeVo;
import com.ai.enums.ErrorTypeEnum;
import com.ai.utils.BaseResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * @Author LiYuanYuan
 * @Description: TODO
 * @Version 1.0
 */
@Slf4j
@RestController
@RequestMapping(ApplicationConstant.API_VERSION+"/agentAssistant")
@Tag(name = "AgentAssistantController", description = "Agent助手")
public class AssistantController {


    @GetMapping("/agentTools")
    @Operation(summary = "agent助手工具", description = "获取agent助手工具")
    public BaseResponse getAgentTools() {

        List<TypeCodeVo> tools = AgentToolEnum.getTools();

        return BaseResponse.success(ErrorTypeEnum.SUCCESS,tools);
    }

}
