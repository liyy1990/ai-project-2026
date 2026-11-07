package com.agent.common.enums;

import com.agent.pojo.vo.TypeCodeVo;

import java.util.ArrayList;
import java.util.List;

/**
 * @Author LiYuanYuan
 * @Description: agent助手工具枚举类
 * @Version 1.0
 */
public enum AgentToolEnum {

    SQL_AGENT("sql_agent","textToSql工具","用于执行SQL查询，返回查询结果的JSON格式，包含查询结果的字段名和字段值"),
    SKILLS_AGENT("skills_agent","skill管理工具","用于管理skill技能，包括添加、删除、修改skill技能"),
    FINANCIAL_AGENT("sequential_agent","金融分析助手","用于分析金融数据，包括股票、债券、货币等"),
    TOUR_ITINERARY_AGENT("tourItineraryAgent","出行行程规划助手","用于规划旅游行程，包括自驾、火车、飞机等"),
    MIXTURE_AGENT("mixture_workflow","旅游规划助手","混合执行任务，用于规划旅游，考虑多个因素，如交通、天气、成本等"),
    ;

    private String toolCode;
    private String toolName;
    private String toolDescription;

    AgentToolEnum(String toolCode, String toolName, String toolDescription) {
        this.toolCode = toolCode;
        this.toolName = toolName;
        this.toolDescription = toolDescription;
    }

    public static List<TypeCodeVo> getTools() {
        List<TypeCodeVo> typeCodeVos = new ArrayList<>();
        for (AgentToolEnum value : AgentToolEnum.values()) {
            TypeCodeVo typeCodeVo = TypeCodeVo.builder()
                    .typeCode(value.toolCode)
                    .typeName(value.toolName)
                    .description(value.toolDescription)
                    .build();
            typeCodeVos.add(typeCodeVo);

        }
        return typeCodeVos;
    }



}
