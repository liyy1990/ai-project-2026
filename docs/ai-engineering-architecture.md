# AI 工程化架构总结

> 项目：ai-project-2026 —— 金融知识库 AI 助手（RAG 问答 + ReAct Agent + 金融业务工具调用）
> 更新日期：2026-10-22

---

## 1. 项目概述

面向金融内部员工，构建覆盖**金融产品、监管制度、助贷业务**知识库的 AI 助手。解决内部制度文档分散、查阅效率低、大模型幻觉、敏感信息泄露、并发调用无管控等问题；对接现有金融微服务体系，提供 RAG 问答、业务工具调用、会话管控能力。

### 1.1 模块拓扑

```
ai-project-2026（Maven 多模块，groupId=org.ai）
├── ai-rag      → 8080  com.ai       RAG 知识库底座（通用能力）
├── ai-agent    → 8081  com.agent    Agent 多智能体底座（通用能力）
├── ai-finance  → 8082  com.finance  金融业务聚合层（本项目建设重点）
└── app/ai-project-front → 5174      Vue3 前端
```

### 1.2 架构总览

```mermaid
flowchart LR
    subgraph 前端
        FE[Vue3 + Element Plus<br/>金融服务菜单]
    end
    subgraph ai-finance[ai-finance :8082 金融聚合层]
        KC[FinanceKnowledgeController]
        RC[FinanceRagController]
        AC[FinanceAgentController]
        TOOL[CreditQuotaTool<br/>RiskRuleValidateTool<br/>ProductInfoQueryTool]
        AOP[JWT拦截 + 审计AOP<br/>全局异常处理]
    end
    subgraph 底座[通用底座模块]
        RAG[ai-rag :8080<br/>知识库/敏感词]
        AG[ai-agent :8081<br/>ReAct/HITL/MCP]
    end
    subgraph 基础设施
        MYSQL[(MySQL)]
        REDIS[(Redis/Redisson)]
        MILVUS[(Milvus<br/>finance_vector_store)]
        DASH[DASHSCOPE<br/>qwen-plus / text-embedding-v3]
        NACOS[Nacos]
    end
    FE -->|/finance/v1 代理| AOP
    AOP --> KC & RC & AC
    AC --> TOOL
    RC -.->|RestTemplate 敏感词| RAG
    KC & RC & AC --> MILVUS & MYSQL & REDIS & DASH
    RAG & AG -.-> NACOS
```

---

## 2. 技术栈全景

### 2.1 AI 应用开发框架

| 技术 | 版本 | 项目中的实际用法 |
|---|---|---|
| Spring AI | 1.1.2 | ChatClient + Advisor 体系（PromptChatMemoryAdvisor / SimpleLoggerAdvisor / QuestionAnswerAdvisor）、VectorStore 统一抽象、TikaDocumentReader、TokenTextSplitter、@Tool/@ToolParam Function Calling |
| Spring AI Alibaba | 1.1.2.2 | DashScope 模型接入（qwen-plus 对话 / text-embedding-v3 向量化）；agent-framework 提供 ReactAgent 与 Hook 体系 |
| Spring AI Alibaba Graph | 1.1.2.2 | ReactAgent.builder() ReAct 编排、RunnableConfig.threadId() 会话路由、BaseCheckpointSaver checkpoint 抽象 |

### 2.2 RAG 全链路

| 环节 | 技术 | 说明 |
|---|---|---|
| 文档解析 | Apache Tika | PDF/Word/Excel/TXT 等多格式统一解析 |
| 分块 | TokenTextSplitter | 按 Token 切分；DashScope Embedding 单次上限 10 条 → 分批入库 |
| 向量化 | text-embedding-v3 | 1024 维输出 |
| 向量存储 | Milvus | 独立 collection（`finance_vector_store` / `vector_store`）业务物理隔离，IVF_FLAT + COSINE |
| 检索 | VectorStore.similaritySearch | topK=5 + similarityThreshold；BM25+RRF 混合检索规划中 |
| 引用溯源 | Document metadata | 文件名 + 分类随回答返回，如 `[finance-loan-rules.txt/LENDING]` |
| 输出 | SSE 流式 | `Flux<String>` + `text/event-stream` |

### 2.3 Agent 多智能体编排

- **ReAct 模式**：`.methodTools()` 注册 @Component 工具 Bean，框架自动推导 ToolDefinition
- **Hook 体系**：
  - `SummarizationHook` —— 分层会话记忆压缩，控制上下文 Token 膨胀
  - `ModelCallLimitHook` —— 单次执行步数上限（8 步），防死循环
- **Redis checkpoint 持久化**：`RedisSaver`（Redisson 实现），Redis 不可用时自动降级 `MemorySaver`
- **HITL 人机审批**：断点中断 + `/hitl/approve` 审批接口（MVP 占位，checkpoint resume 迭代中）
- **MCP 工具封装 / GraalVM Python Skill**（ai-agent）：FileSystemSkillRegistry 外部技能热加载

### 2.4 存储与中间件

| 组件 | 用途 |
|---|---|
| MySQL + MyBatis-Plus + Druid | 知识库元数据（finance_knowledge_file）、审计日志（finance_operate_log）、产品数据（finance_product） |
| Redis（Redisson/Lettuce） | 会话记忆、checkpoint、Redis key 前缀按模块隔离（`finance:agent:thread:`） |
| Nacos | 服务注册发现 + 配置中心（本地验证可 `-D` 关闭） |
| RestTemplate + OkHttp | 聚合层服务间调用，JwtForwardInterceptor 自动透传用户身份 |

### 2.5 安全与生产稳定性

- **JWT（jjwt）**：拦截器鉴权，三模块共用 `ai.jwt.*` 密钥体系，无 token 返回 401
- **AOP 操作审计**：`@FinanceLoggerRecord` 环绕通知，记录操作人/Agent 名/动作/耗时，落库 finance_operate_log
- **统一异常体系**：`BaseResponse / ErrorTypeEnum / BusinessException` 三模块共用错误码，前端 request.js 按 code 统一判定
- **敏感词拦截**：ai-finance 经 RestTemplate 调 ai-rag 敏感词接口，上游不可用时降级跳过
- **Langfuse**：链路追踪（依赖已引入，正式接入为演进项）
- **Springdoc OpenAPI**：接口文档

### 2.6 前端联调

- **Vue3 + Element Plus + Vite**
- SSE 用原生 `fetch + ReadableStream` 逐块渲染（不走 axios）
- Vite 代理三后端：`/api → 8080`、`/agent/v1 → 8081`、`/finance/v1 → 8082`
- 一级菜单「金融服务」：金融知识库 / 金融助手对话 / 金融智能体

---

## 3. 关键架构设计决策

| 决策 | 方案 | 理由 |
|---|---|---|
| 模块定位 | ai-finance 作为 **HTTP 聚合层**，仅依赖 ai-rag jar 拿通用工具类 | 避免多模块 autoconfigure 冲突；RAG/Agent 链路独立实现，保持聚合层纯粹 |
| 向量库隔离 | 独立 collection `finance_vector_store` | 金融文档与通用知识物理隔离，优于 metadata 过滤 |
| Redis 隔离 | key 前缀 `finance:agent:thread:` | 与 ai-agent checkpoint 空间互不污染 |
| 工具注册 | `.methodTools()` 注入 @Tool Bean | 框架自动推导 ToolDefinition，避免手动构建遗漏导致启动失败 |
| 统一鉴权 | 复用 ai.jwt.* 配置前缀 + 同一密钥 | 三模块 token 互通，前端一套登录态 |

---

## 4. 已验证能力（E2E 实测）

| # | 验证项 | 结果 |
|---|---|---|
| 1 | 无 JWT 访问 `/finance/v1/**` | 401 拦截生效 |
| 2 | JWT 分页查询知识库 | 200，BaseResponse 统一格式 |
| 3 | Agent 对话（/agent/chat） | 真实 LLM 响应，ReAct 工具调用链路正常 |
| 4 | RAG 空库提问 | SSE 流式优雅提示 |
| 5 | 文档上传 | Tika 解析 + 分块 + Milvus 向量化入库成功 |
| 6 | RAG 检索入库内容 | 命中 + 引用溯源 + 流式输出 |
| 7 | 审计 AOP | finance_operate_log 记录 operator/agent_name/cost_ms |

---

## 5. 演进路线图

| 优先级 | 演进项 | 说明 |
|---|---|---|
| P0 | BM25 + 向量混合检索、RRF 融合、CrossEncoder 重排序 | 提升召回质量 |
| P0 | 异步文档入库 + 进度状态机 | 当前同步入库，大文件体验差 |
| P1 | Sentinel 熔断限流 | 大模型网关熔断 + 接口限流，隔离 AI 侧故障 |
| P1 | Langfuse 链路追踪 | Recall@K / P95 延迟 / Token 消耗统计 |
| P1 | PII 脱敏 AOP | 身份证/手机号/银行卡号正则掩码 |
| P2 | 会话级 Token 预算管控、多模型降级（qwen-plus → qwen-turbo） | 成本与容灾 |
| P2 | Nacos Discovery 服务发现调用（替换硬编码 baseURL） | 生产化 |
| P2 | Docker 私有化部署 + CI/CD | 交付 |

---

## 6. 关键代码索引

| 能力 | 文件 |
|---|---|
| 金融聚合层启动类 | `ai-finance/src/main/java/com/finance/FinanceApplication.java` |
| RAG 流式对话 | `ai-finance/.../controller/rag/FinanceRagController.java` |
| ReAct Agent | `ai-finance/.../controller/agent/FinanceAgentController.java` |
| 金融 Function Calling | `ai-finance/.../core/tools/CreditQuotaTool.java` 等 3 个 |
| 审计 AOP | `ai-finance/.../aspect/FinanceLoggerAspect.java` |
| checkpoint 配置 | `ai-finance/.../config/RedisSaverConfig.java` |
| 通用底座 RAG | `ai-rag/.../controller/rag/KnowledgeController.java` |
| 通用底座 Agent | `ai-agent/.../controller/agent/AgentChatController.java` |
