package com.agent.controller.recruitment.node;

import com.agent.common.enums.ApproveEnum;
import com.agent.common.enums.ResumeStatusEnum;
import com.agent.pojo.dto.ResumeScoringDto;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import lombok.extern.slf4j.Slf4j;

import java.util.Map;

/**
 * @Author LiYuanYuan
 * @Description: 发送拒绝通知节点
 * @Version 1.0
 */
@Slf4j
public class SendRejectionNode implements NodeAction {

    @Override
    public Map<String, Object> apply(OverAllState state) throws Exception {
        String candidateName = state.value("candidateName")
                .map(Object::toString)
                .orElse("候选人");
        String screeningResult = state.value("screeningResult")
                .map(obj -> ((ResumeScoringDto) obj).getReason())
                .orElse("简历筛选不满足要求！");
        String rejectMsg = "尊敬的 " + candidateName + "：\n"
                + "感谢您投递我们公司的职位。\n"
                + "很遗憾，经过初步评估，您的简历暂未达到当前岗位要求。\n"
                + "原因：" + screeningResult + "\n\n"
                + "我们已将您的简历录入人才库，未来有合适机会会主动联系您。";

        /** TODO 发送拒绝通知 */
        log.info("[拒绝通知节点] 发送拒绝通知: {}", rejectMsg);

        return Map.of(
                "status", ResumeStatusEnum.REJECTED.getCode(),
                "rejectMsg", rejectMsg,
                "final_decision", ApproveEnum.REJECT.getCode()
        );
    }
}
