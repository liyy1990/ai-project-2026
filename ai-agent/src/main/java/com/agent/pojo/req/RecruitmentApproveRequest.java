package com.agent.pojo.req;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;

/**
 * @Author LiYuanYuan
 * @Description: HR确认评分请求
 * @Version 1.0
 */
@Data
public class RecruitmentApproveRequest implements Serializable {

    /**
     * 会话线程ID
     */
    @NotBlank(message = "会话线程ID不能为空")
    private String threadId;

    /**
     * 审批结果
     * pass: 通过
     * reject: 拒绝
     * skip: 跳过
     */
    private String approveResult;
    /**
     * 审批意见
     */
    private String approvalOpinion;

    /**
     * 审批阶段
     */
    private String stage;


}
