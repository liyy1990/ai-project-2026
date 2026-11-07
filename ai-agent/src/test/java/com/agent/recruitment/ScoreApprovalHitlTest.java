package com.agent.recruitment;

import com.alibaba.cloud.ai.graph.CompiledGraph;
import com.alibaba.cloud.ai.graph.NodeOutput;
import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.action.InterruptionMetadata;
import com.alibaba.cloud.ai.graph.OverAllState;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 评分确认 HITL 流程集成测试。
 *
 * <p>验证流程：
 * <pre>
 *   1. 启动工作流（传入简历文本 + 目标岗位）
 *   2. 工作流执行至 score_approval 节点时中断（InterruptionMetadata）
 *   3. 模拟 HR 确认评分 → 设置 score_approved=true 并恢复执行
 *   4. 验证流程顺利进入 gen_questions（笔试题生成）阶段
 * </pre>
 *
 * <p>前置条件：
 * <ul>
 *   <li>Redis 已启动（RedisSaver 依赖）</li>
 *   <li>DashScope API Key 已配置（LLM 调用）</li>
 *   <li>ai-agent 应用上下文可正常加载</li>
 * </ul>
 *
 * @Author LiYuanYuan
 * @Version 1.0
 */
@Slf4j
@SpringBootTest
class ScoreApprovalHitlTest {

    @Autowired
    @Qualifier("hrRecruitmentGraph")
    private CompiledGraph compiledGraph;

    @Test
    @DisplayName("HR确认评分后流程进入笔试题生成阶段")
    void testScoreApprovalHitlFlow() throws Exception {

        String threadId = "test-score-approval-" + UUID.randomUUID();
        log.info("========== 评分确认HITL测试开始，threadId={} ==========", threadId);

        // ====== 1. 构造初始输入：简历文本 + 目标岗位 ======
        Map<String, Object> inputs = new LinkedHashMap<>();
        inputs.put("input", """
                姓名：张三
                电话：13800138000
                邮箱：zhangsan@example.com
                学历：硕士
                毕业院校：浙江大学 计算机科学与技术
                工作年限：5年
                当前职位：高级Java开发工程师
                目标岗位：Java后端开发工程师

                技能清单：
                - Java基础：JVM调优、并发编程、JUC
                - 框架：Spring Boot、Spring Cloud、MyBatis-Plus
                - 中间件：Redis、RabbitMQ、ElasticSearch
                - 数据库：MySQL（分库分表、慢查询优化）
                - 工程化：Docker、K8s、Jenkins、Git

                工作经历：
                1. 某互联网公司 高级Java开发（2021-至今）
                   - 负责订单系统重构，QPS从500提升至5000
                   - 设计分布式事务方案，基于Seata实现
                2. 某科技公司 Java开发（2019-2021）
                   - 参与微服务拆分，从单体迁移至Spring Cloud
                """);
        inputs.put("targetPosition", "Java后端开发工程师");
        inputs.put("candidateName", "张三");

        // ====== 2. 创建 RunnableConfig（携带 threadId 供 RedisSaver 持久化） ======
        RunnableConfig config = RunnableConfig.builder()
                .threadId(threadId)
                .build();

        // ====== 3. 启动工作流，收集执行输出直到中断 ======
        log.info("--- 阶段1：启动工作流，等待 score_approval 中断 ---");

        List<NodeOutput> phase1Outputs = new ArrayList<>();
        InterruptionMetadata interruption = null;

        // stream 返回 Flux<NodeOutput>，block 逐条消费
        var flux = compiledGraph.stream(inputs, config);

        try {
            flux.toIterable().forEach(output -> {
                phase1Outputs.add(output);
                String nodeName = output.node();

                if (output instanceof InterruptionMetadata) {
                    log.info("[阶段1] 收到中断信号，来源节点：{}", nodeName);
                } else {
                    log.info("[阶段1] 节点完成：{}", nodeName);
                }
            });
        } catch (Exception e) {
            log.warn("[阶段1] 流执行异常（可能为中断导致）：{}", e.getMessage());
        }

        // 从输出中找到 InterruptionMetadata
        for (NodeOutput output : phase1Outputs) {
            if (output instanceof InterruptionMetadata meta) {
                interruption = meta;
                break;
            }
        }

        // ====== 验证1：确认工作流在 score_approval 节点中断 ======
        log.info("--- 验证1：确认 score_approval HITL 中断 ---");
        assertNotNull(interruption, "工作流应在 score_approval 节点产生 InterruptionMetadata 中断");

        // 验证中断节点是 score_approval
        String interruptNode = interruption.node();
        log.info("[验证1] 中断节点：{}", interruptNode);
        assertEquals("score_approval", interruptNode,
                "中断应发生在 score_approval 节点，实际: " + interruptNode);

        // 验证中断元数据中包含评分信息
        String scoreSummary = interruption.metadata("score_summary")
                .map(Object::toString).orElse("");
        String scoreGrade = interruption.metadata("score_grade")
                .map(Object::toString).orElse("");
        log.info("[验证1] 评分摘要：{}", scoreSummary);
        log.info("[验证1] 评分等级：{}", scoreGrade);
        assertFalse(scoreSummary.isEmpty(), "中断元数据应包含评分摘要");

        // ====== 4. 模拟 HR 确认评分：设置 score_approved=true 并恢复 ======
        log.info("--- 阶段2：模拟HR确认评分，恢复执行 ---");

        // 更新状态：HR 确认通过
        RunnableConfig updatedConfig = compiledGraph.updateState(
                config, Map.of("score_approved", true));
        assertNotNull(updatedConfig, "updateState 应返回更新后的配置");

        // 恢复执行
        RunnableConfig resumeConfig = updatedConfig.withResume();
        List<NodeOutput> phase2Outputs = new ArrayList<>();
        AtomicBoolean reachedGenQuestions = new AtomicBoolean(false);
        AtomicBoolean reachedSendQuestions = new AtomicBoolean(false);
        AtomicBoolean reachedEnd = new AtomicBoolean(false);

        try {
            compiledGraph.stream(Map.of(), resumeConfig).toIterable().forEach(output -> {
                phase2Outputs.add(output);
                String nodeName = output.node();
                log.info("[阶段2] 节点完成：{}", nodeName);

                if ("gen_questions".equals(nodeName)) {
                    reachedGenQuestions.set(true);
                }
                if ("send_questions".equals(nodeName)) {
                    reachedSendQuestions.set(true);
                }
                if (output.isEND()) {
                    reachedEnd.set(true);
                }
            });
        } catch (Exception e) {
            log.warn("[阶段2] 流执行异常：{}", e.getMessage());
        }

        // ====== 验证2：确认流程进入笔试题生成阶段 ======
        log.info("--- 验证2：确认流程进入 gen_questions 阶段 ---");
        log.info("[验证2] 阶段2节点列表：{}", phase2Outputs.stream().map(NodeOutput::node).toList());

        assertTrue(reachedGenQuestions.get(),
                "HR确认后流程应进入 gen_questions（笔试题生成）阶段");

        log.info("[验证2] gen_questions 节点已到达 ✅");

        // ====== 验证3（可选）：确认流程继续到 send_questions 并结束 ======
        if (reachedSendQuestions.get()) {
            log.info("[验证3] send_questions 节点已到达 ✅");
        }
        if (reachedEnd.get()) {
            log.info("[验证3] 工作流正常结束 END ✅");
        }

        // ====== 打印最终状态摘要 ======
        log.info("========== 测试结果摘要 ==========");
        log.info("threadId: {}", threadId);
        log.info("阶段1节点: {}", phase1Outputs.stream()
                .filter(o -> !(o instanceof InterruptionMetadata))
                .map(NodeOutput::node).toList());
        log.info("中断节点: {}", interruptNode);
        log.info("评分等级: {}", scoreGrade);
        log.info("阶段2节点: {}", phase2Outputs.stream().map(NodeOutput::node).toList());
        log.info("进入gen_questions: {}", reachedGenQuestions.get());
        log.info("进入send_questions: {}", reachedSendQuestions.get());
        log.info("到达END: {}", reachedEnd.get());
        log.info("========== 测试通过 ✅ ==========");
    }

    @Test
    @DisplayName("工作流Bean正常注入")
    void testBeanInjection() {
        assertNotNull(compiledGraph, "hrRecruitmentWorkflow Bean 应正常注入");
        log.info("hrRecruitmentWorkflow Bean 注入成功，节点数: {}",
                compiledGraph.getKeyStrategyMap().size());
    }
}
