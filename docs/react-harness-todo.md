# ReAct Harness 项目待办清单

> 生成时间：2025-01-15
> 项目：ai-project-2026 / ai-finance 模块
> 框架版本：Spring Boot 3.5.3 + Spring AI 1.1.2 + Aliyun DashScope qwen-plus

---

## 一、已完成交付 ✅

| # | 交付项 | 状态 | 说明 |
|---|--------|------|------|
| 1 | ReAct 五态状态机 | ✅ | PLANNING → ACTING → OBSERVING → SUMMARIZING → FINISHED/ERROR/PAUSED |
| 2 | CircuitBreaker 熔断 | ✅ | 最大迭代 12 轮 / 全局超时 5 分钟 / 无效循环连续 3 轮 |
| 3 | ContextWindowManager 上下文治理 | ✅ | 滑动窗口（保留最近 6 轮）+ 智能摘要（超 12 轮触发 LLM 压缩） |
| 4 | ToolExecutionPipeline 工具执行管道 | ✅ | Jackson JSON 序列化 + QPS 限流（内存滑窗）+ 独立超时 + 输出截断（2000字符）+ 审计回调 |
| 5 | HitlApprovalInterceptor HITL 拦截 | ✅ | 工具名 + 参数 key 双维度拦截（LoanApprovalDecisionTool 高风险，amount/额度/限额 参数拦截） |
| 6 | ReActCheckpointService | ⚠️ 降级 ENABLE=false | BaseCheckpointSaver API 签名与 1.1.2.2 不兼容 |
| 7 | ReActEventBus 事件总线 | ✅ | runId 定向订阅 + 全局广播（支持 SSE / 审计落库 / OTel 订阅） |
| 8 | SSE 启动 / HITL 恢复 / 状态查询 API | ✅ | /finance/v1/react/loan/start /loan/hitl/resume /run/{runId} /runs |
| 9 | Mock 小贷工具集 | ✅ | CreditReportTool / AntiFraudScoreTool / BusinessInfoTool / LoanApprovalDecisionTool + 3 个现有工具 |
| 10 | 前端"金融模块"一级菜单 + 四个二级页面 | ✅ | 运行面板(SSE实时流) / 可观测(指标占位) / 工具审计(占位+Mock) / 断点续跑(降级占位) |

---

## 二、代码中的 TODO 注释清单

| 文件 | 行号 | 内容 |
|------|------|------|
| `CreditReportTool.java` | 33 | `// TODO 调用真实征信 API，走 OkHttp / RestTemplate + 签名鉴权 + 超时重试` |
| `AntiFraudScoreTool.java` | — | 同上模式，反欺诈真实 API 对接 |
| `BusinessInfoTool.java` | — | 同上模式，工商信息真实 API 对接 |
| `LoanApprovalDecisionTool.java` | — | 同上模式，风控决策 API 对接 |
| `ReActObservabilityController.java` | 39 | `// TODO ReActCheckpointService 降级模式暂未启用真实快照` |
| `ReActObservabilityController.java` | 55 | `// TODO 接入 finance_react_audit_log 表` |
| `ReActObservabilityController.java` | 67 | `// TODO 接入 OpenTelemetry / Langfuse / Prometheus` |
| `ToolExecutionPipeline.java` | — | QPS 限流当前用内存滑窗，分布式场景需换 Redis + Lua |
| `ReActEventBus.java` | — | 当前仅内存订阅，跨进程事件需 Redis Pub/Sub |

---

## 三、外部依赖缺失清单

| 依赖 | 用途 | 当前状态 | 接入建议 |
|------|------|----------|----------|
| **真实征信 API** | 替换 CreditReportTool Mock | ❌ 未接入 | 百行征信 / 朴道征信 / 银联征信，按 SDK 规范签名鉴权 |
| **真实反欺诈 API** | 替换 AntiFraudScoreTool Mock | ❌ 未接入 | 同盾 / 百融云创 / 腾讯天御 |
| **真实工商信息 API** | 替换 BusinessInfoTool Mock | ❌ 未接入 | 企查查 / 天眼查 / 爱企查 OpenAPI |
| **Redis** | Checkpoint 持久化 + 分布式限流 + EventBus 广播 | ❌ 本地无 Redis | `brew install redis` 或 Docker 启动；当前降级为 MemorySaver |
| **ai-agent MCP Server** | 远程工具动态挂载 | ❌ 未启用（已在 application.yml 禁用） | 启动 ai-agent 模块后将 `spring.ai.mcp.client.enabled=true` |
| **OpenTelemetry / Langfuse / Prometheus** | 可观测指标采集 | ❌ 未接入 | 参考文章 4.3 节，桥接 ReActEventBus 全局订阅者 |
| **审计落库表** | finance_react_audit_log | ❌ 未建表 | DDL + Mapper + ReActEventBus 新增全局订阅者同步落库 |

---

## 四、占位设计文档

### 4.1 Fact Protocol 事件总线扩展

```java
// ReActEventBus 新增全局订阅者机制
public void subscribeAll(Consumer<ReActEvent> listener) { ... }

// 预定义全局订阅者
- AuditLogSubscriber  → finance_react_audit_log 表（MyBatis-Plus BatchInsert）
- OtelSpanSubscriber → ReAct 五态事件转 OTel Span/Attribute
- MetricsSubscriber  → Micrometer Counter/Gauge（run.count, tool.duration.ms, circuit.breaker.triggered）
```

### 4.2 OTel 桥接设计

```
ReActEventBus.globalSubscribers
  ├── OtelSpanSubscriber
  │     run.started      → Span Start, setAttribute("run.id", runId)
  │     think.created    → Span Event "LLM PLANNING", attribute("iteration", n)
  │     tool.call.*      → Child Span per tool call, setAttribute("tool.name", name, "cost.ms", ms, "success", bool)
  │     run.finished      → Span End, setAttribute("final.state", state, "total.iterations", n)
  │
  └── LangfuseBridge
        把上述事件转成 Langfuse Trace/Span（复用已有的 Langfuse starter）
```

### 4.3 审计落库表结构

```sql
CREATE TABLE finance_react_audit_log (
    id            BIGINT PRIMARY KEY AUTO_INCREMENT,
    run_id        VARCHAR(32) NOT NULL COMMENT 'ReAct 运行ID',
    trace_id      VARCHAR(32) NOT NULL COMMENT '链路追踪ID',
    tool_name     VARCHAR(128) NOT NULL COMMENT '工具名',
    args          TEXT COMMENT '调用参数(JSON)',
    result        TEXT COMMENT '执行结果(截断后)',
    cost_ms       INT NOT NULL COMMENT '耗时毫秒',
    success       TINYINT NOT NULL COMMENT '0失败 1成功',
    error_msg     VARCHAR(512) COMMENT '失败原因',
    iteration     INT COMMENT 'ReAct 当前迭代轮次',
    current_state VARCHAR(32) COMMENT '执行时状态',
    operator      VARCHAR(64) COMMENT '触发用户',
    create_time   DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_run_id (run_id),
    INDEX idx_tool_name (tool_name),
    INDEX idx_create_time (create_time)
) COMMENT 'ReAct 工具调用审计日志';
```

---

## 五、后续演进路线图

| 阶段 | 内容 | 优先级 |
|------|------|--------|
| **Phase 1 · 稳定化** | 真实征信/反欺诈/工商 API 对接；Redis 启用；审计表 + 全局订阅者 | P0 |
| **Phase 2 · 增强** | OTel/Langfuse 指标桥接；MethodToolCallback 参数名映射增强（解决 snake_case vs camelCase）；Checkpoint 恢复功能 | P1 |
| **Phase 3 · 规模化** | Graph 框架（LangChain4j）集成；分布式 EventBus（Redis Pub/Sub）；ToolCallback 动态热插拔；HITL 审批流持久化 | P2 |
| **Phase 4 · 智能化** | RAG + ReAct 混合架构；多智能体协作（Planner/Executor/Critic）；技能（Skill）动态加载；Agent 自反思 | P3 |

---

## 六、关键技术决策记录

| 决策 | 选择 | 原因 |
|------|------|------|
| 状态机驱动方式 | 手动五态 switch-case，而非 Graph DSL | 文章明确指出"把模型不确定性收敛到单节点"，手动驱动最确定、最可控 |
| 工具调用方式 | ToolCallback.call(String) + Jackson JSON 序列化 | Spring AI 1.1.2 标准接口；反射找 execute(Map) 不适用于 MethodToolCallback |
| 上下文治理策略 | 滑动窗口（6轮）+ 智能摘要（12轮触发） | 平衡推理质量与 Token 成本；超阈值自动压缩不阻塞主循环 |
| 熔断三层设计 | 最大迭代 / 全局超时 / 无效循环 | 覆盖 ReAct 最常见的三类卡死场景 |
| HITL 触发规则 | 工具名 + 参数 key 双维度 | LoanApprovalDecisionTool 高风险 + amount/额度/限额 参数级拦截 |
| Checkpoint 降级 | ENABLE=false | Graph 1.1.2.2 BaseCheckpointSaver API 签名变更，后续升级后恢复 |
| MCP 连接 | 已禁用 | 开发环境无 ai-agent MCP Server，application.yml 设 enabled=false |
| JWT 放行 | /finance/v1/react/** 免鉴权 | 开发调试方便；生产环境去掉 excludePathPatterns |
