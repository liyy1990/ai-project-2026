package com.agent.common.utils;

import lombok.Data;

import java.io.Serializable;

/**
 * @Author LiYuanYuan
 * @Description: TODO
 * @Version 1.0
 */
@Data
public class ChatRequest implements Serializable {

//    private String threadId;
    private String message;
    private String sessionId;

}
