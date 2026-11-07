package com.agent.pojo.req;

import lombok.Data;

/**
 * @Author LiYuanYuan
 * @Description: HR审批Offer请求参数
 * @Version 1.0
 */
@Data
public class ApproveOfferRequest {

    /**
     * 会话线程ID
     */
    private String threadId;

    /**
     * Offer文本（必填）
     */
    private String offerText;
}
