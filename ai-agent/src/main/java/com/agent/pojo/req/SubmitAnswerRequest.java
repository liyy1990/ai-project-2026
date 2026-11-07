package com.agent.pojo.req;

import lombok.Data;

import java.io.Serializable;

/**
 * @Author LiYuanYuan
 * @Description: 候选人提交笔试答案请求
 * @Version 1.0
 */
@Data
public class SubmitAnswerRequest implements Serializable {

    /**
     * 会话线程ID
     */
    private String threadId;

    /**
     * 笔试答案文本（必填）
     */
    private String answers;
}
