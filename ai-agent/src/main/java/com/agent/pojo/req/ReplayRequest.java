package com.agent.pojo.req;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;

/**
 * 时间旅行请求参数 — 从指定 Checkpoint 恢复并重放后续节点
 */
@Data
public class ReplayRequest implements Serializable {

    /** 原始会话线程ID（可以带 -replay- 后缀或完整 Redis key，后端会自动归一化） */
    @NotBlank(message = "threadId 不能为空")
    private String threadId;

    /** 目标快照的 checkPointId（来自 /checkpoint/history 接口返回的 snapshots[].checkpointId） */
    @NotBlank(message = "checkPointId 不能为空")
    private String checkPointId;
}
