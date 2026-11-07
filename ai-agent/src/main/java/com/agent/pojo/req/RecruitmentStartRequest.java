package com.agent.pojo.req;

import lombok.Data;

import java.io.Serializable;

/**
 * @Author LiYuanYuan
 * @Description: 启动招聘流程请求
 * @Version 1.0
 */
@Data
public class RecruitmentStartRequest implements Serializable {

    /**
     * 简历文件ID（知识库-简历 file_type=02 的文件ID，用户从列表手动选择）
     * 与 resumeText 二选一，优先使用 resumeFileId：由第一个节点从向量数据库读取简历全文
     */
    private String resumeFileId;

    /**
     * 简历文件名（仅用于日志与前端展示，可不传）
     */
    private String resumeFileName;

    /**
     * 简历文本（兼容旧调用：未选择简历文件时可直接传入文本）
     */
    private String resumeText;

    /**
     * 目标岗位（必填）
     */
    private String targetPosition;

    /**
     * 候选人姓名
     */
    private String candidateName;
}
