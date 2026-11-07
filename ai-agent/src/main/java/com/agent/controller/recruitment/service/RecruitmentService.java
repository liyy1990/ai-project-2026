package com.agent.controller.recruitment.service;

import com.agent.pojo.req.RecruitmentStartRequest;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/**
 * @Author LiYuanYuan
 * @Description: TODO
 * @Version 1.0
 */
@Service
public class RecruitmentService {


    public Map<String, Object> buildInputState(RecruitmentStartRequest request) {
        Map<String, Object> input = new HashMap<>();
        input.put("input", request.getResumeText());
        // 简历来源：优先由第一个节点从向量库读取用户手动选择的简历文件
        if (request.getResumeFileId() != null && !request.getResumeFileId().isBlank()) {
            input.put("resumeFileId", request.getResumeFileId());
            input.put("resumeFileName", request.getResumeFileName() == null ? "" : request.getResumeFileName());
        }
        input.put("candidateName", request.getCandidateName());
        input.put("targetPosition", request.getTargetPosition());
        input.put("status", "RECEIVED");
        input.put("messages", new ArrayList<>());
        return input;
    }

}
