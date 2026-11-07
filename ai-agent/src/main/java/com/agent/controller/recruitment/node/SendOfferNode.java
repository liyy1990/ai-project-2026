package com.agent.controller.recruitment.node;

import com.agent.pojo.dto.CandidateResumeDto;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import lombok.extern.slf4j.Slf4j;

import java.util.Map;

import static com.agent.common.enums.ResumeStatusEnum.OFF_GENERATED;

/**
 * @Author LiYuanYuan
 * @Description: 发送offer通知 节点
 * @Version 1.0
 */
@Slf4j
public class SendOfferNode implements NodeAction {
    @Override
    public Map<String, Object> apply(OverAllState state) throws Exception {
        String candidateName = state.value("candidateName")
                .map(Object::toString)
                .orElse("候选人");
        String currentPosition = state.value("resumeObj")
                .map(v -> ((CandidateResumeDto) v).getCurrentPosition())
                .orElse("高级工程师");
        String candidatePosition = state.value("candidatePosition")
                .map(Object::toString)
                .orElse(currentPosition);

        // 走到此节点的前提：offer_approval_node 已审批通过（offer_approved=true）
        log.info("[发送offer通知节点] 候选人 {} 接受 offer", candidateName);

        // 拼接offer通知书
        String offerMsg = "【录用通知书】\n\n" +
                "尊敬的 " + candidateName + "：\n"
                + "感谢您投递我们公司的职位。\n"
                + "您已通过面试，我们很高兴的通知您。\n"
                + "您已被录用为 " + candidatePosition + " 职位。\n"
                + "请您在收到本通知后 3 天内确认回复确认。\n"
                + "如果您有任何问题，请随时与我们联系。";

        /* TODO 发送offer通知*/

        log.info("[发送offer通知节点] 发送offer通知: {}", offerMsg);

        // final_decision 为终态标识，仅在此节点写 "OFFER_SENT"
        return Map.of(
                "status", OFF_GENERATED.getCode(),
                "final_decision", "OFFER_SENT",
                "offerMsg", offerMsg
        );
    }
}
