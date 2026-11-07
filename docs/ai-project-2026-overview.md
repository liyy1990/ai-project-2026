# ai-project-2026 项目全景文档

> 一套基于 Spring AI / Spring AI Alibaba 的企业级 AI 工程化实践项目，覆盖 **RAG 知识库、多智能体编排、金融垂直 AI 助手** 三大业务模块 + Vue3 前端。
> 本文档由项目实际开发过程沉淀，所有能力均经过本地端到端实测验证。

---

## 目录

1. [项目总览](#1-项目总览)
2. [系统架构](#2-系统架构)
3. [技术栈全景](#3-技术栈全景)
4. [模块详解](#4-模块详解)
5. [核心流程图解](#5-核心流程图解)
6. [技术亮点](#6-技术亮点)
7. [工程实践与踩坑记录](#7-工程实践与踩坑记录)
8. [端到端实测结果](#8-端到端实测结果)
9. [演进路线](#9-演进路线)
10. [附录：接口与代码索引](#10-附录接口与代码索引)

---

## 1. 项目总览

### 1.1 项目定位

ai-project-2026 是一个**多模块 AI 工程化平台**，在同一套基础设施（MySQL / Redis / Milvus / Nacos / DashScope）之上构建三个递进层次的业务服务：

| 模块 | 端口 | 定位 | 核心价值 |
|---|---|---|---|
| **ai-rag** | 8080 | RAG 知识库平台 | 多格式文档入库、向量检索问答、引用溯源、敏感词/热词管控、用户与审计 |
| **ai-agent** | 8081 | 多智能体平台 | ReAct 智能体、工具调用（文件/技能/SQL）、HITL 人机协同、checkpoint 状态回溯 |
| **ai-finance** | 8082 | 金融知识助手（聚合层） | 金融垂直 RAG + 业务 Function Calling，对接存量微服务体系的安全合规样板 |
| **ai-project-front** | 5172~5174 | Vue3 单页应用 | 统一入口，SSE 流式渲染，10+ 业务页面 |

### 1.2 项目背景

解决三类真实痛点：

- **知识检索效率低**：制度文档分散、人工查阅慢，大模型直答幻觉严重 → 用 RAG 让回答「有据可依、可溯源」
- **复杂任务无法自动化**：文件处理、SQL 分析、审批流等多步任务 → 用 ReAct Agent + 工具生态让模型「会动手」
- **AI 不可控风险**：敏感信息泄露、越权访问、上下文爆炸 → 用鉴权、审计、脱敏、记忆压缩让 AI「可控可查」

### 1.3 总体架构图

```mermaid
flowchart TB
    subgraph Client["浏览器"]
        FE["Vue3 + Element Plus SPA<br/>(Vite 5172~5174)"]
    end

    subgraph Agg["聚合层"]
        FIN["ai-finance :8082<br/>金融知识助手<br/>(聚合 + 自研RAG/Agent)"]
    end

    subgraph Core["核心服务层"]
        RAG["ai-rag :8080<br/>RAG 知识库平台"]
        AGENT["ai-agent :8081<br/>多智能体平台"]
    end

    subgraph Infra["基础设施层"]
        MYSQL[("MySQL<br/>MyBatis-Plus + Druid")]
        REDIS[("Redis<br/>Redisson/Lettuce")]
        MILVUS[("Milvus<br/>vector_store / finance_vector_store")]
        NACOS["Nacos<br/>注册 + 配置中心"]
    end

    subgraph External["外部能力"]
        LLM["DashScope<br/>qwen-plus / text-embedding-v3"]
        TAVILY["Tavily 联网搜索"]
        ECS["远程 ECS (SFTP)<br/>文件服务"]
        LANGFUSE["Langfuse 链路追踪"]
    end

    FE -->|"/api/v1 → 8080<br/>/agent/v1 → 8081<br/>/finance/v1 → 8082"| FIN
    FIN -->|"/rag/knowledge 文档解析入库<br/>(RestTemplate + JWT透传)"| RAG
    FIN -->|"对话/检索"| LLM
    RAG --> LLM
    RAG --> TAVILY
    AGENT --> ECS
    RAG --> INFRA
    FIN --> INFRA
    AGENT --> INFRA
    RAG -.-> NACOS
    FIN -.-> NACOS
    RAG & FIN -.-> LANGFUSE
```

**聚合层设计说明**：ai-finance 不是孤立 Demo，它通过 `RestTemplate + OkHttp + JwtForwardInterceptor` 对接 ai-rag 的文档解析入库能力（透传用户 JWT 身份），自身实现金融垂直的 RAG 检索、Agent 编排与安全合规——这正是「与现有微服务体系深度集成」的架构表达。

---

## 2. 系统架构

### 2.1 Maven 多模块结构

```
ai-project-2026/
├── ai-rag/          # RAG 知识库平台 (8080)
├── ai-agent/        # 多智能体平台 (8081)
├── ai-finance/      # 金融知识助手 (8082) ← 聚合层
├── app/
│   └── ai-project-front/   # Vue3 前端
├── docs/            # 项目文档
└── pom.xml          # 父 POM（统一依赖管理）
```

每个后端模块遵循相同的四层架构：

```
controller/        REST 接口层（统一 POST + BaseResponse）
service/           业务编排层
infrastructure/    基础设施（config / properties / util / interceptor / client）
pojo/              dto / entity / vo
```

### 2.2 统一技术决策

| 决策项 | 方案 | 理由 |
|---|---|---|
| 接口风格 | 全部 POST + `/模块/v1/**` 前缀 | 统一防缓存、统一鉴权切面、避免 RESTful 语义争议 |
| 响应格式 | `BaseResponse<T>` + `ErrorTypeEnum` 错误码 | 三模块共用一套错误码体系，前端统一解析 |
| 鉴权 | JWT（jjwt），三模块共享同一签名密钥 | 登录一次（ai-rag `/v1/user/login`），全链路通行 |
| 身份透传 | `UserContextHolder`（ThreadLocal）+ 拦截器 | 聚合层调用下游时通过 `JwtForwardInterceptor` 透传原始身份 |
| 向量隔离 | 每模块独立 collection（`vector_store` / `finance_vector_store`）+ Redis key 前缀隔离（`finance:agent:thread:`） | 多业务共用 Milvus/Redis 但数据物理隔离 |
| 流式输出 | SSE（`text/event-stream` + `Flux<String>`） | 前端 `fetch + ReadableStream` 逐块渲染 |
| 配置中心 | Nacos（`optional:` 前缀，本地可脱离） | 生产托管配置，本地开发零依赖 |

### 2.3 关键技术选型对比结论

- **Milvus** 而非 ES-only：向量语义召回是 RAG 主链路，IVF_FLAT + COSINE，1024 维（text-embedding-v3）
- **RedisSaver** 而非 MemorySaver：Agent 断点续跑需要跨进程持久化；Redis 不可用时自动降级内存
- **agent-framework ReactAgent** 而非手写编排：Hook 体系（Summarization / ModelCallLimit）开箱即用
- **Tika** 解析：一套代码覆盖 PDF/Word/Excel/PPT/TXT 等 15+ 格式

---

## 3. 技术栈全景

### 3.1 AI 应用与工程化

| 分类 | 技术 | 项目中的实际用法 |
|---|---|---|
| AI 开发框架 | Spring AI 1.1.2 | ChatClient、Advisor 体系（PromptChatMemoryAdvisor / SimpleLoggerAdvisor / QuestionAnswerAdvisor）、VectorStore 抽象、`@Tool` Function Calling、TikaDocumentReader、TokenTextSplitter |
| 模型接入 | Spring AI Alibaba（DashScope） | qwen-plus 对话、text-embedding-v3 向量化（1024 维，单批 10 条分批入库） |
| Agent 编排 | Spring AI Alibaba agent-framework 1.1.2.2 / graph-core | ReactAgent.builder()、`.methodTools()` 工具注册、RunnableConfig.threadId() 会话路由、Hook 体系 |
| RAG 检索 | Milvus（spring-ai-starter-vector-store-milvus） | 独立 collection 业务隔离、similaritySearch topK、IVF_FLAT + COSINE |
| 文档解析 | Apache Tika | PDF/Word/Excel/PPT/TXT/LOG/MD/CSV/JSON/XML/HTML/RTF/ODT/EPUB/MSG/EML 等 15+ 格式 |
| 联网搜索 | Tavily | ai-rag 联网搜索工具，弥补知识库时效性 |
| 链路追踪 | Langfuse | 依赖已引入（AI 调用 trace） |
| 模型网关 | OkHttp + RestTemplate | 聚合层服务间调用、超时控制 |

### 3.2 Agent 多智能体

| 能力 | 实现 |
|---|---|
| ReAct 规划执行 | ReactAgent（思考→工具→观察→回答循环） |
| 任务路由 | LlmRoutingMutiAgent 多 Agent 智能路由 |
| 任务快照持久化 | RedisSaver（Redisson）checkpoint，按 threadId 存取 |
| 断点续跑 / 状态回溯 | checkpoint history + replay（Redis 克隆 fork 新线程，零污染） |
| HITL 人机审批 | 工作流中断 → 审批接口恢复（HR 招聘工作流、金融 Agent） |
| 会话记忆压缩 | SummarizationHook 分层记忆，控制 Token 上下文膨胀 |
| 防失控 | ModelCallLimitHook 单次执行步数上限 |
| 工具生态 | 文件工具（SFTP 远程 ECS）、Python/Shell 技能工具、SQL 工具、联网搜索 |
| 技能系统 | FileSystemSkillRegistry 外部技能目录 + autoLoad/autoReload 热更新（GraalVM Python） |
| MCP | **已落地**：ai-agent 经 `spring-ai-starter-mcp-server-webmvc` 把 9 个 @Tool 工具（文件/SQL/出行/天气）以 SSE 暴露为 MCP Server（`/sse` + `/mcp/message`）；ai-finance 经 `spring-ai-starter-mcp-client-webflux` 连接，远程工具经 `toolCallbackProviders` 与本地金融工具共存注入 ReactAgent（端到端实测通过） |

### 3.3 安全与合规

| 能力 | 实现 |
|---|---|
| 认证鉴权 | JWT 拦截器（三模块统一密钥 + claim `userName`），前端 token 以字符串处理 Long 防精度丢失 |
| 身份上下文 | ThreadLocal UserContextHolder + JwtForwardInterceptor 跨服务透传 |
| 操作审计 | AOP 环绕通知（`@FinanceLoggerRecord` 等），落库 operator/agent_name/cost_ms |
| PII 脱敏 | PIIDetectionHook（身份证/手机号等组合正则，单 Hook 合并匹配避免重复注册冲突） |
| 敏感词拦截 | 敏感词管理（DB + Redis 缓存）+ RAG/对话入口拦截 |
| SQL 安全 | SQL Agent 语法校验、危险语句（DROP/DELETE 无 WHERE 等）拦截 |
| 异常治理 | 统一 BaseResponse + 全局异常处理器 + 保留完整堆栈 |

### 3.4 前端与联调

| 技术 | 用法 |
|---|---|
| Vue3 + Pinia + Vue Router | SPA，路由守卫 + 登录态 |
| Element Plus | 表格（show-overflow-tooltip）、el-upload drag 拖拽多文件、手风琴组件 |
| SSE 渲染 | 原生 fetch + ReadableStream 逐块解析（不依赖 EventSource，支持 POST） |
| Vite 代理 | `/api/v1→8080`、`/agent/v1→8081`、`/finance/v1→8082`，JWT 自动附带 |
| 安全解析 | 响应安全 JSON 解析器（超出安全整数范围的数值转字符串保精度） |
| 大文件 | multipart 500MB 限制、上传 5 分钟超时、手动批量上传队列 |

### 3.5 基础设施与交付

MySQL（MyBatis-Plus + Druid）、Redis（Redisson/Lettuce）、Nacos（注册 + 配置）、Maven 多模块、Docker 容器化、Actuator 健康检查、Springdoc OpenAPI、GraalVM Python（python-language 经 Maven 依赖注入 Polyglot Engine）。

---

## 4. 模块详解

### 4.1 ai-rag —— RAG 知识库平台（8080）

**功能域**：

| 域 | 接口（统一 POST） | 说明 |
|---|---|---|
| 用户 | `/v1/user/*` | 登录签发 JWT（claim: userName）、用户管理 |
| 知识库 | `/api/v1/knowledge/*` | 文件上传（drag 多文件手动批量）、分页、删除 |
| RAG 对话 | `/api/v1/chat/streamChatSession` | SSE 流式 + 会话记忆 + 知识检索 + Tavily 联网 |
| 运维 | `/api/v1/operateLog` | 操作日志分页/批量删除（ids 查询参数） |
| 管控 | 敏感词 / 热词 | DB + Redis 缓存，对话入口拦截 |

**RAG 链路**：

```
Tika 解析 → 清洗 → TokenTextSplitter 分块 → DashScope 向量化（10条/批）
  → Milvus vector_store 入库 → 元数据落 MySQL
检索：问题向量化 → similaritySearch(topK) → 组装上下文 → qwen-plus 流式生成
  → 引用溯源（文件名/分类 metadata 随回答返回）
```

### 4.2 ai-agent —— 多智能体平台（8081）

**Agent 矩阵**（均基于 ReactAgent + methodTools 工具注入）：

| Agent | 能力 | 关键实现点 |
|---|---|---|
| FilesAgent | 文件列表 / 删除 / 上传 | 工具通过 SFTP 操作**远程 ECS**（禁止本地路径）；上传接口异常保留完整堆栈；`@Qualifier("filesReactAgent")` 区分多 Bean |
| SkillsAgent | 技能发现与执行 | FileSystemSkillRegistry 加载外部目录技能，autoLoad+autoReload 热更新；PythonTool 防御式加载（失败跳过不阻塞启动）；ShellTool2 可配置工作区 + 60s 超时 + 500 行输出上限；启动打印技能目录/预扫描数/已加载技能 |
| SqlAgent | 自然语言查库 | 结果优先从 messages 中取脱敏后的 AssistantMessage.getText()，仅空时回退 state.output；危险 SQL 拦截 |
| HR 招聘工作流 | 多节点流程 + HITL | 意图识别→节点执行→人工审批→继续；模板变量与工作流产出严格匹配（StTemplateRenderer 校验） |
| 思考智能体 | LlmRoutingMutiAgent | 多 Agent 智能路由（注意：子 Agent instruction 中引用未定义模板变量会导致启动失败） |

**Checkpoint 状态回溯（核心亮点）**：

- RedisSaver 按 threadId 持久化每一步状态快照
- `getStateHistory`：查询快照历史，按流程阶段排序，暴露 latestNode/latestNext
- `replayFromCheckpoint`：**Redis 空间克隆** fork 出新线程重放，原线程历史零污染；相比节点级回放提速 **2.4 倍**（实测 16.53s），返回重放经过节点列表（completedNodes）与最终节点
- 前端 Checkpoint 手风琴按节点分组展示快照版本，一键「时间旅行」，与父组件联动切换 HITL 步骤

### 4.3 ai-finance —— 金融知识助手（8082，聚合层）

**为什么是聚合层**：金融业务不重复造轮子——文档解析入库复用 ai-rag（RestTemplate + JWT 透传），自身专注金融垂直能力：

| 能力 | 接口 | 说明 |
|---|---|---|
| 知识入库 | `POST /finance/v1/knowledge/uploadFiles` | Tika 解析 → TokenTextSplitter 分块 → DashScope 分批向量化（10条/批）→ Milvus `finance_vector_store` → 元数据落库 `finance_knowledge_file` |
| 知识管理 | `pageQuery` / `delete` | 分页查询、删除（同步清 Milvus + DB） |
| RAG 问答 | `POST /finance/v1/rag/ragSession` | 敏感词拦截 → similaritySearch(topK=5) → ChatClient SSE 流式 + 引用溯源 sources |
| 智能体 | `POST /finance/v1/agent/chat` | ReactAgent + 3 个金融工具 + RedisSaver（前缀 `finance:agent:thread:`）+ SummarizationHook + ModelCallLimitHook |
| HITL | `POST /finance/v1/agent/hitl/approve` | 人工审批恢复执行 |

**金融 Function Calling 工具**（`@Tool` + methodTools 注册，框架自动推导 ToolDefinition）：

| 工具 | 职责 | 当前实现 / 降级策略 |
|---|---|---|
| CreditQuotaTool | 额度查询 | MVP mock（默认 50000），预留上游接口 |
| RiskRuleValidateTool | 规则校验 | switch-case 规则引擎 MVP，预留规则中台对接 |
| ProductInfoQueryTool | 金融产品查询 | DB 查询 `finance_product`，异常降级 mock 数据 |

**安全合规**：`/finance/v1/**` 全量 JWT 拦截（401 无 token）；`@FinanceLoggerRecord` AOP 审计落库（operator / agent_name / cost_ms）；`FinanceGlobalExceptionHandler` 统一异常；OkHttp 客户端独立超时配置。

### 4.4 ai-project-front —— Vue3 前端

**页面矩阵**（侧边栏一级菜单）：

- 首页
- 用户管理 / 操作日志
- RAG 管理：知识库（drag 上传+批量）、RAG 对话、AI 对话
- AGENT 管理：Agent 对话、思考智能体、Agent 小工具、SQL 助手
- 金融服务：金融知识库、金融助手对话、金融智能体
- 敏感词管理 / 热词管理
- HR 招聘（工作流 + Checkpoint 时间旅行回滚）

**工程细节**：

- SSE：`fetch + ReadableStream`，逐块 append 渲染，支持取消
- 请求层：`String()` 序列化所有参数（Long ID 精度）、安全 JSON 解析器、5 分钟大文件超时、JWT 自动注入
- 上传：el-upload drag 模式 + 预览表格（文件图标/大小/类型标签/状态/移除）

---

## 5. 核心流程图解

### 5.1 RAG 问答全链路（SSE）

```mermaid
sequenceDiagram
    participant U as 用户(前端)
    participant C as Controller
    participant R as RAG Service
    participant M as Milvus
    participant L as qwen-plus

    U->>C: POST /finance/v1/rag/ragSession (SSE)
    C->>C: JWT 拦截器鉴权 → UserContextHolder
    C->>R: 敏感词校验
    R->>M: 问题 embedding + similaritySearch(topK=5)
    M-->>R: 命中文档块(含 metadata)
    R->>R: 组装 Prompt(上下文+引用元数据)
    R->>L: ChatClient 流式调用
    L-->>U: Flux<String> 逐块 SSE 输出
    Note over U: 页面逐字渲染 + 末尾展示引用来源
```

### 5.2 Agent ReAct + 工具执行

```mermaid
sequenceDiagram
    participant U as 用户
    participant A as ReactAgent
    participant T as @Tool 工具
    participant R as RedisSaver

    U->>A: POST /finance/v1/agent/chat (threadId)
    A->>R: 读取 checkpoint 恢复会话状态
    loop ReAct 循环(ModelCallLimit 兜底)
        A->>A: LLM 思考决定是否调用工具
        A->>T: 参数校验通过后调用(额度/规则/产品)
        T-->>A: 工具结果
        A->>R: 写入新 checkpoint
    end
    A-->>U: 最终回答(SSE)
```

### 5.3 Checkpoint 时间旅行回滚

```mermaid
flowchart LR
    A[查询快照历史<br/>getStateHistory] --> B[用户选定 checkpoint<br/>+ 目标节点]
    B --> C[Redis 空间克隆<br/>fork 新 threadId]
    C --> D[快照状态恢复<br/>注入 skip 决策]
    D --> E[从目标节点重放<br/>stream null,snapshotConfig]
    E --> F[新线程结果返回<br/>原线程历史零污染]
```

实测：**16.53s 完成重放，较节点级回滚提速 2.4 倍，原线程零污染**。

### 5.4 HR 招聘 HITL 工作流

```mermaid
flowchart TB
    S[简历解析] --> SC[初筛评分] --> I{HITL 中断<br/>人工审批}
    I -->|批准| IV[面试安排] --> OF[Offer 审批]
    I -->|拒绝| RE[流程终止]
    OF --> END[END 节点]
    END -.->|可从历史快照回退| A
```

---

## 6. 技术亮点

### 6.1 聚合层微服务集成模式
ai-finance 不是独立 Demo：通过 RestTemplate + OkHttp + **JWT 透传拦截器** 复用 ai-rag 文档能力，自研垂直 RAG/Agent，共享统一鉴权与错误码体系——完整演绎「AI 能力嵌入存量微服务体系」。

### 6.2 Checkpoint 时间旅行（零污染状态回溯）
RedisSaver 快照 + **Redis 空间克隆 fork 新线程**重放，解决传统节点级回滚的三宗罪：原线程历史污染、中断响应写错 threadId、重放慢。实测提速 2.4 倍。

### 6.3 分层会话记忆，治 Token 膨胀
SummarizationHook 自动摘要压缩历史 + 会话内存 Advisor 分层，长会话 Token 消耗受控；ModelCallLimitHook 兜底防 Agent 死循环。

### 6.4 多层级数据物理隔离
Milvus 独立 collection、Redis key 前缀（`finance:agent:thread:`）、MySQL 独立业务表（finance_ 前缀）——同一套基础设施跑多业务互不干扰。

### 6.5 Function Calling 工程化
`@Tool/@ToolParam` + `.methodTools()` 注入，由框架自动推导 ToolDefinition（避免手工构建遗漏 toolDefinition 导致启动失败）；工具入参校验、异常降级 mock、超时控制全套。

### 6.6 技能热更新系统
FileSystemSkillRegistry（autoLoad + autoReload）加载外部目录技能文件，PythonTool 防御式加载（初始化失败跳过不阻塞 Agent 启动），ShellTool2 白名单工作区 + 60s 超时 + 500 行输出截断——技能改动**无需重启服务**。

### 6.7 SSE 全链路流式
后端 `Flux<String>` + 前端 fetch/ReadableStream，RAG 与 Agent 两条链路统一流式；引用溯源 sources 随流返回，回答可验证。

### 6.8 长整数精度安全
前端全链路 Long ID 以字符串传递（`String()` 序列化 + 安全 JSON 解析器把超范围数值转字符串），杜绝 JS 精度丢失引发的更新/删除错位。

### 6.9 AOP 审计 + PII 脱敏
环绕通知自动落库操作人（JWT 解析）、耗时；PIIDetectionHook 单 Hook 组合正则（绕开同枚举值重复注册冲突），身份证/手机号全链路脱敏。

### 6.10 防御式工程细节
- 文件上传异常保留完整堆栈（拒绝模糊的「文件名上传失败」）
- SqlAgent 结果抽取优先脱敏 messages，兜底 state.output
- Milvus 批量写入按 Embedding API 上限（10 条）分批，规避限流
- Redis 不可用时 Agent 降级 MemorySaver 继续运行

---

## 7. 工程实践与踩坑记录

> 真实开发过程中沉淀的经验，均已转化为代码约束。

| # | 踩坑 | 解法 |
|---|---|---|
| 1 | koa-connect 包装 Express 中间件导致 ctx.state 丢失 | 改用原生 Koa 中间件重写 |
| 2 | 手工构建 MethodToolCallback 遗漏 toolDefinition，启动失败 | 统一 `.methodTools()` 注入 @Component 工具 Bean |
| 3 | 远程上传误传本地路径 → ECS 目录不存在 | 强制使用 AliyunEscUtil 自身远程路径配置 |
| 4 | Next.js chatui 经 Vite 代理根路径 API 被 SPA fallback 返回 HTML，JSON.parse 崩溃 | chatui 直连 8081 |
| 5 | 同一 PIIType 注册多个 DetectionHook 冲突 | 合并单 Hook 组合正则 |
| 6 | ClasspathSkillRegistry 默认 /tmp 符号链接异常（macOS） | FileSystemSkillRegistry + 显式 basePath |
| 7 | 系统安装的 GraalVM Python 不被 Polyglot 识别 | python-language 以 Maven 依赖进 classpath |
| 8 | 工作流模板引用未定义变量 {analysis_result}，StTemplateRenderer 校验失败 | 模板变量与工作流实际产出严格对齐 |
| 9 | IDEA 未导入新 Maven 模块 → ClassNotFoundException（classpath 挂错模块） | 共享 runConfigurations XML 固定模块绑定 |
| 10 | 三模块 JWT 密钥漂移 → 签名校验 401 | 兜底密钥统一，生产用环境变量/Nacos 注入 |

---

## 8. 端到端实测结果

### ai-finance 全量验证（全部通过）

| # | 验证项 | 结果 |
|---|---|---|
| 1 | 无 JWT 访问 `/finance/v1/**` | 401 拦截生效 |
| 2 | JWT 分页查询知识库 | 200，BaseResponse 统一格式 |
| 3 | Agent 对话 | 真实 LLM 响应，ReAct 工具链路正常 |
| 4 | RAG 空库提问 | SSE 流式优雅提示 |
| 5 | 上传文档（LENDING 分类） | Tika 解析 + 分块 + 向量化入库成功 |
| 6 | 检索刚入库内容 | 命中 + 引用溯源 `[finance-loan-rules.txt/LENDING]` + 流式输出 |
| 7 | 审计 AOP | `finance_operate_log` 落库 operator/agent_name/cost_ms |

### HR 招聘 Checkpoint 回滚验证

- 快照历史按节点分组排序、latestNode/latestNext 正确
- replay 16.53s（节点级回滚的 1/2.4），completedNodes 精确
- 原线程历史零污染（fork 线程隔离验证通过）

---

## 9. 演进路线

### P0（进行中）
- BM25 + 向量混合检索、RRF 融合、CrossEncoder 重排序（当前为纯向量 topK）
- 文档异步入库 + 知识库缓存一致性
- PII 脱敏 AOP 在 ai-finance 全链路铺开

### P1
- Langfuse 链路追踪正式接入（依赖已引入）：Recall@K、P95 延迟、Token 消耗看板
- Sentinel 熔断限流 + 多模型主备降级
- 会话级 Token 预算管控、用量统计与阈值告警
- Nacos 服务发现全模块启用（当前本地调试可 `-D` 关闭）

### P2
- LLM-as-Judge + Spring AI Evaluator 离线评测集，A/B 迭代分块与检索策略
- Docker Compose / 私有化部署交付，CI/CD 打通
- 敏感词规则中台化，金融规则引擎替换 switch-case MVP

---

## 10. 附录：接口与代码索引

### 接口速查

| 模块 | 路径 | 方式 | 说明 |
|---|---|---|---|
| ai-rag | `/v1/user/*` | POST | 登录/用户管理 |
| ai-rag | `/api/v1/knowledge/*` | POST | 知识库管理 |
| ai-rag | `/api/v1/chat/streamChatSession` | POST | RAG 对话（SSE） |
| ai-rag | `/api/v1/operateLog` | POST | 审计日志（batchDelete 用 ids 查询参数） |
| ai-agent | `/agent/v1/filesAgent/upload` | POST | 文件上传（远程 ECS） |
| ai-agent | `/agent/v1/*`（skills/sql/hr 等） | POST | 各 Agent 能力 |
| ai-agent | HR 招聘 `/checkpoint/history` `/checkpoint/replay` | GET / POST | 快照历史与时间旅行 |
| ai-finance | `/finance/v1/knowledge/uploadFiles` `pageQuery` `delete` | POST | 知识入库/管理 |
| ai-finance | `/finance/v1/rag/ragSession` | POST | 金融 RAG（SSE + 引用） |
| ai-finance | `/finance/v1/agent/chat` | POST | 金融 Agent |
| ai-finance | `/finance/v1/agent/hitl/approve` | POST | HITL 审批 |

### 核心代码索引

| 文件 | 内容 |
|---|---|
| `ai-finance/.../controller/rag/FinanceKnowledgeController.java` | 文档解析→分块→向量化入库 |
| `ai-finance/.../controller/rag/FinanceRagController.java` | 检索 + SSE + 引用溯源 |
| `ai-finance/.../controller/agent/FinanceAgentController.java` | ReactAgent + Hook + RedisSaver |
| `ai-finance/.../infrastructure/interceptor/JwtTokenInterceptor.java` | JWT 鉴权 |
| `ai-agent/.../controller/HrRecruitmentDemoController.java` | checkpoint 回滚参考实现 |
| `ai-agent/.../controller/RecruitmentController.java` | 状态回溯增强版 |
| `ai-rag/.../controller/ChatController.java` | RAG 对话 SSE |
| `app/ai-project-front/vite.config.js` | 三后端代理配置 |
| `app/ai-project-front/src/api/finance.js` | 金融模块 API 封装 |

---

*文档版本：v1.0 ｜ 基于 2026-10 实际代码与端到端实测沉淀*
