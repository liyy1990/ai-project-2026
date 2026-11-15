package com.ai.pojo.dto;

import com.ai.pojo.dto.PageQueryDTO;
import lombok.*;

import java.util.Date;

/**
 * @Author LiYuanYuan
 * @Description: 操作日志查询参数
 * @Version 1.0
 */

@ToString
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OperateLogDto extends PageQueryDTO{

    /**
     * 类名
     */
    private String className;

    /**
     * 方法名
     */
    private String methodName;

    /**
     * 操作类型：EDIT 编辑类 / MODEL 模型访问类
     */
    private String operateType;

    /**
     * 请求时间戳
     */
    private Date requestTime;

    /**
     * 请求参数
     */
    private String requestParams;
}
