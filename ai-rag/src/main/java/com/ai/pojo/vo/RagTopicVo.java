package com.ai.pojo.vo;

import lombok.Builder;
import lombok.Data;

import java.io.Serializable;

/**
 * @Author LiYuanYuan
 * @Description: TODO
 * @Version 1.0
 */
@Builder
@Data
public class RagTopicVo implements Serializable {
    private String conversationId;

}
