# ai-finance 金融 AI 服务模块 + 前端菜单 实施计划

## Context

项目当前有两个后端模块：`ai-rag`(8080, 包 `com.ai`) 提供 RAG 知识库能力，`ai-agent`(8081, 包 `com.agent`) 提供 Agent/ReAct/HITL 能力。需要新建 **`ai-finance`** 模块（端口 8082, 包 `com.finance`）作为金融业务 **HTTP 聚合层**：

- **只依赖 ai-rag 的 jar**（拿 BaseResponse/ErrorTypeEnum/BusinessException/ResultUtils/JwtUtil 通用工具类），**不依赖 ai-agent 的 jar**（避免 autoconfigure 冲突 + 保持聚合层纯粹）
- **自己实现完整的 RAG 链路**（Milvus 独立 collection `finance_vector_store`，物理隔离金融知识库）
- **自己实现金融专属 ReAct Agent**（3 个金融 Function Calling 工具 + Redis checkpoint + HITL 审批）
- 通过 **RestTemplate + Nacos Discovery** 调用 ai-rag 的敏感词接口、ai-agent 的 SQL 工具等已暴露能力
- 前端新增一级菜单 "金融服务"，含 3 个子页面

---

## 后端改动

### 1. 根 pom.xml — 加 module

**文件**: `/Users/liyuan/IDEAWorkSpace/ai-project-2026/pom.xml`

在 `<modules>` 里加一行 `<module>ai-finance</module>`。

### 2. ai-finance/pom.xml — 新建

- `parent`: `ai-project-2026`
- `artifactId`: `ai-finance`
- `server.port`: `8082`（在 application.yml 里）

**依赖分层**:

1. **工具类 jar 依赖**（只 ai-rag，不 ai-agent）
   ```xml
   <dependency><groupId>org.ai</groupId><artifactId>ai-rag</artifactId></dependency>
   ```
   作用：拿到 BaseResponse、ErrorTypeEnum、BusinessException、ResultUtils、JwtUtil、JwtProperties 配置绑定（ai.jwt.* 同前缀）。ai-finance 主类在 `com.finance` 包，Spring Boot 默认不扫 `com.ai`，ai-rag 的 Bean 不会被误注册。

2. **Spring Boot**: `spring-boot-starter-web` + `aop` + `data-redis` + `webflux`（reactor 流式响应 SSE 需要）

3. **Spring Cloud Alibaba**: `nacos-discovery` + `nacos-config`（服务发现 + 配置中心）

4. **Spring AI**: `spring-ai-alibaba-starter-dashscope`（ChatModel + EmbeddingModel）+ `spring-ai-starter-vector-store-milvus` + `spring-ai-advisors-vector-store` + `spring-ai-transformers` + `spring-ai-tika-document-reader` + `spring-ai-autoconfigure-model-chat-memory`

5. **Spring AI Alibaba**: `spring-ai-alibaba-agent-framework` + `spring-ai-alibaba-graph-core`（ReAct Agent + HITL + checkpoint）

6. **基础设施**: `redisson-spring-boot-starter` + `mysql-connector-java` + `mybatis-plus-spring-boot3-starter` + `druid-spring-boot-starter` + `jjwt-api`（+ jjwt-impl/jjwt-jackson runtime）+ `springdoc-openapi` + `lombok` + `fastjson` + `okhttp`（金融工具 HTTP 调用 + RestTemplate Nacos 发现）

7. **显式锁版本**: `com.github.jsqlparser:jsqlparser:4.9`（防传递旧版）

### 3. 启动类 + application.yml

**FinanceApplication.java**（`com.finance.FinanceApplication`）
```java
@EnableDiscoveryClient
@MapperScan("com.finance.**.mapper")
@SpringBootApplication
public class FinanceApplication { ... }
```
主类在 `com.finance` 包 → Spring Boot 默认只扫此包及子包 → ai-rag 的 Bean 不会被误扫（虽然 jar 在 classpath）。

**application.yml**（`src/main/resources/`）
- `server.port: 8082`
- `spring.application.name: ai-finance`
- Nacos 复用 ai-rag 的 MySQL/Redis/DashScope 配置（shared-configs 或 bootstrap.yml）
- **关键隔离**: `spring.ai.vectorstore.milvus.collection-name: finance_vector_store`
- `spring.servlet.multipart.max-file-size / max-request-size: 500MB`
- `ai.jwt.*`（复用 ai-rag 同一密钥配置前缀）
- `spring.aop.proxy-target-class: true`
- `finance.upstream.rag.base-url: http://localhost:8080`（开发期硬编码；Nacos Discovery 可用后改成服务名调用）
- `finance.upstream.agent.base-url: http://localhost:8081`

### 4. RestTemplate + Nacos 发现配置

**RestTemplateConfig.java**
- `@Bean RestTemplate`（拦截器链路：JwtForwardInterceptor 自动转发 Authorization 头）
- 开发期直接用 baseURL 调用；生产期加 Nacos Discovery Client 做服务发现（`loadBalancerClient.choose("ai-rag")`）

**JwtForwardInterceptor**（RestTemplate 拦截器）
- 从 UserContextHolder 取当前 JWT，转发给下游 ai-rag/ai-agent（内部调用鉴权）

### 5. 横切三件套（复制改 target package）

| 类 | 来源模板 | 改动 |
|---|---|---|
| **FinanceGlobalExceptionHandler** | `ai-agent/.../AiAgentGlobalExceptionHandler.java` | basePackages=`com.finance.controller`，日志前缀改 `[ai-finance]`。BusinessException 从 ai-rag jar import（`com.ai.utils.BusinessException`），ErrorTypeEnum 同理。 |
| **JwtTokenInterceptor** + **WebMvcConfig** | `ai-agent/.../JwtTokenInterceptor.java` | 拦截路径 `/finance/v1/**`，放行 `/finance/v1/auth/**`、SSE 端点（可选）、Swagger。JwtProperties 从 ai-rag jar import |
| **UserContextHolder** | 从 ai-agent jar import 或新建同功能 ThreadLocal | ai-rag jar 没提供这个类，新建一个：`ThreadLocal<String> currentUserName` + get/set/remove |

> 注意：JwtUtil 可以从 ai-agent jar import（ai-finance 没依赖 ai-agent jar 所以不行），或直接用 jjwt API 写一份简单的 parse JWT 方法。由于 ai-rag jar 没 JwtUtil，我们自己写一个 FinanceJwtUtil 或直接用 jjwt。

### 6. Config 类

| Config | 职责 |
|---|---|
| **FinanceVectorStoreConfig** | 手动创建 `MilvusVectorStore` Bean，collectionName=`finance_vector_store`，embeddingDimension=1024。starter autoconfigure 因 `@ConditionalOnMissingBean` 自动跳过。 |
| **RedisSaverConfig** | RedissonClient + RedisSaver（checkpoint 持久化）。Redis key prefix 用 `finance:agent:thread:` 与 ai-agent 的 `agent:approve_interrupted:` 隔离。MVP 用 MemorySaver fallback。 |
| **OkHttpConfig** | OkHttpClient Bean（金融工具 HTTP 调用，connectTimeout 5s, callTimeout 30s, retryOnConnectionFailure=true） |
| **MybatisPlusConfig** | 分页插件 |

### 7. Controller + Service（MVP）

**FinanceKnowledgeController** `@RequestMapping("/finance/v1/knowledge")`
- `POST /uploadFiles`: MultipartFile → TikaDocumentReader 解析 → TokenTextSplitter 分块（chunkSize=1024, overlap=128）→ 分批写入 VectorStore（DashScopeEmbedding API 单次上限 10 条）→ 同步入库 `finance_knowledge_file` 表。MVP 同步，异步入库状态机 TODO。
- `POST /pageQuery`: 分页查询文件元数据
- `POST /delete`: 删表记录 + 从 VectorStore 删向量

**FinanceRagController** `@RequestMapping("/finance/v1/rag")`
- `POST /ragSession`: SSE 流式 RAG 对话。Pipeline：
  1. 敏感词拦截（调用 ai-rag `/api/v1/sensitiveWords/check` 接口 via RestTemplate，MVP 先本地查同一张 sensitive_words 表）
  2. **向量检索**（MVP，BM25+RRF 留 TODO）
  3. DashScopeRerankModel 重排 Top N
  4. ChatClient 注入上下文 → `Flux<String>` SSE 流式返回
  5. 引用溯源 sources（文件名+片段）随回复一起返回

**FinanceAgentController** `@RequestMapping("/finance/v1/agent")`
- `POST /chat`: SSE 流式 ReAct Agent。Compose：DashScopeChatModel + RedisSaver（checkpoint）+ SummarizationHook（Token 压缩）+ 3 个金融 Tool Bean。
- `POST /hitl/approve`: HITL 人工审批接口（额度超限人工确认），updateState + resume 执行。

### 8. Function Calling 金融工具（核心业务价值）

`com.finance.core.tools/` 包，每个 Tool 用 `@Tool` 注解（Spring AI Alibaba Agent Framework）：

| 工具 | 描述 | 实现 |
|---|---|---|
| **CreditQuotaTool** | 额度查询（按身份证/产品查额度） | OkHttp 调用内部 mock API 或金融微服务（MVP 固定返回 50000） |
| **RiskRuleValidateTool** | 规则校验（交易金额/频次/地域合规检查） | 本地规则引擎（MVP switch-case），后续接 Drools |
| **ProductInfoQueryTool** | 金融产品信息查询（产品名/利率/期限） | 查 `finance_product` MySQL 表（MVP 静态 Map 模拟） |

### 9. ai-rag 下游调用封装（RestTemplate 聚合）

`com.finance.service.upstream/` 包：

| Service | 被调接口 | 用途 |
|---|---|---|
| **AiRagUpstreamService** | ai-rag `/api/v1/sensitiveWords/check` | 敏感词检测（金融敏感词规则可能与通用不同，但复用同表） |

后续可扩展：AiAgentUpstreamService 调 ai-agent 的 `/agent/v1/filesAgent/*`（金融文档上传到 ECS 共享文件系统）、SQL Agent 内部查询等。

### 10. Entity + Mapper + DB 表

| 表 | 字段 | 用途 |
|---|---|---|
| **finance_knowledge_file** | id, file_name, file_path, category(PRODUCT/REGULATION/LENDING), category_detail, chunk_count, vector_ids(JSON), upload_user, create_time | 金融知识库文件元数据 |
| **finance_operate_log** | id, operator, agent_name, action, thread_id, detail, cost_ms, create_time | 金融操作审计日志 |
| **finance_product** | id, product_name, rate, period, risk_level, description, create_time | 金融产品基础数据（ProductInfoQueryTool 用） |

### 11. 操作审计 AOP

**FinanceLoggerAspect** + `@FinanceLoggerRecord` 注解
- 切点：`@annotation(FinanceLoggerRecord)`，标注在 FinanceKnowledgeController 和 FinanceAgentController 的方法上
- 逻辑：around advice，记录 operator（从 UserContextHolder 取）+ agent_name + action + thread_id + cost_ms + 入参摘要 → 写入 `finance_operate_log` 表

---

## 前端改动

### vite.config.js — 加代理

**文件**: `/Users/liyuan/IDEAWorkSpace/ai-project-2026/app/ai-project-front/vite.config.js`

在 proxy 里新增：
```javascript
'/finance/v1': {
  target: 'http://localhost:8082',
  changeOrigin: true,
  timeout: 300000,
  proxyTimeout: 300000
}
```

### src/api/finance.js — 新建

```javascript
import request from '@/utils/request'
const financeBase = '/finance/v1'

export function financeUploadFiles(formData) {
  return request({ baseURL: '', url: `${financeBase}/knowledge/uploadFiles`, method: 'post', data: formData, timeout: 300000 })
}
export function financeKnowledgePage(data) {
  return request({ baseURL: '', url: `${financeBase}/knowledge/pageQuery`, method: 'post', data })
}
export function financeKnowledgeDelete(ids) {
  return request({ baseURL: '', url: `${financeBase}/knowledge/delete`, method: 'post', params: { ids } })
}
// RAG 对话用原生 fetch（SSE 流式），单独封装
export function financeAgentChat(data) {
  return request({ baseURL: '', url: `${financeBase}/agent/chat`, method: 'post', data, timeout: 180000 })
}
export function financeAgentApprove(data) {
  return request({ baseURL: '', url: `${financeBase}/agent/hitl/approve`, method: 'post', data })
}
```

### Layout.vue — 加一级菜单

**文件**: `/Users/liyuan/IDEAWorkSpace/ai-project-2026/app/ai-project-front/src/layouts/Layout.vue`

在 RAG 管理和 AGENT 管理之间加：
```html
<el-sub-menu index="finance-manage">
  <template #title>
    <el-icon><Money /></el-icon><span>金融服务</span>
  </template>
  <el-menu-item index="/finance-knowledge">
    <el-icon><Reading /></el-icon><template #title>金融知识库</template>
  </el-menu-item>
  <el-menu-item index="/finance-chat">
    <el-icon><ChatDotRound /></el-icon><template #title>金融助手对话</template>
  </el-menu-item>
  <el-menu-item index="/finance-agent">
    <el-icon><Cpu /></el-icon><template #title>金融智能体</template>
  </el-menu-item>
</el-sub-menu>
```
import 补 `Money`（@element-plus/icons-vue）；defaultOpeneds computed 加 financeSubMenus.includes(route.path) → finance-manage。

### router/index.js — 加路由

**文件**: `/Users/liyuan/IDEAWorkSpace/ai-project-2026/app/ai-project-front/src/router/index.js`

在 `/` children 里 RAG 管理和 AGENT 管理之间加 3 个路由。

### 新增 3 个 Vue 组件（src/views/）

| 文件 | 参考 | 核心差异 |
|---|---|---|
| **FinanceKnowledge.vue** | KnowledgeList.vue | 调 `/finance/v1` 接口，新增文件分类下拉（金融产品/监管制度/助贷业务） |
| **FinanceChat.vue** | RagChat.vue | SSE 流式调 `/finance/v1/rag/ragSession`，展示引用溯源 sources |
| **FinanceAgent.vue** | AgentChat.vue | ReAct Agent 多轮 + HITL 审批弹窗（额度超限人工确认） |

---

## 聚合层与 ai-rag/ai-agent 解耦验证

| 能力 | ai-finance 来源 | 解耦方式 |
|---|---|---|
| 异常体系 BaseResponse/BusinessException/ErrorTypeEnum | ai-rag jar import | 统一错误码让前端 request.js 生效 |
| JWT 解析（配置绑定 ai.jwt.*） | ai-rag jar 的 JwtProperties | 同一密钥，不与 ai-rag/ai-agent 冲突 |
| RAG 知识库链路 | **ai-finance 自己实现** | Milvus collection `finance_vector_store` 物理隔离 |
| 敏感词检测 | ai-rag HTTP 调用 `/api/v1/sensitiveWords/check` | 同 MySQL schema，开发期也可本地查同表 |
| ReAct Agent + HITL | **ai-finance 自己实现** | Redis key prefix `finance:agent:thread:` 与 ai-agent 隔离 |
| Spring AI Alibaba Graph | ai-finance pom 自己引入 | 独立 Spring Boot 进程，无 autoconfigure 冲突 |

---

## MVP 与后续迭代边界

| 本期实现 | TODO 后续迭代 |
|---|---|
| 纯向量检索 + DashScopeRerankModel | BM25 + RRF 混合检索 |
| 同步入库 | 异步入库 + 进度状态机 |
| OkHttp mock 金融工具返回 | 接真实金融微服务 API |
| try-catch 降级 + ModelCallLimitHook | Sentinel 熔断限流（大模型网关 + 接口限流） |
| 操作审计 AOP | PII 脱敏 AOP、敏感词 AOP 化 |
| Redis checkpoint + HITL 审批 | 会话级 Token 预算管控、Langfuse 链路追踪 |
| RestTemplate 硬编码 baseURL | Nacos Discovery Service 调用 + 负载均衡 |
| — | Docker 私有化部署 + docker-compose |
| — | 多模型降级（qwen-plus → qwen-turbo 级联失败） |
| — | SQL 危险语句拦截（金融 Agent 内部数据查询工具） |

---

## 关键文件清单

**后端新建**:
```
ai-finance/
├── pom.xml
├── src/main/java/com/finance/
│   ├── FinanceApplication.java
│   ├── constant/ApplicationConstant.java
│   ├── config/
│   │   ├── FinanceVectorStoreConfig.java
│   │   ├── RedisSaverConfig.java
│   │   ├── OkHttpConfig.java
│   │   ├── MybatisPlusConfig.java
│   │   ├── RestTemplateConfig.java
│   │   └── JwtForwardInterceptor.java
│   ├── controller/
│   │   ├── rag/FinanceKnowledgeController.java
│   │   ├── rag/FinanceRagController.java
│   │   └── agent/FinanceAgentController.java
│   ├── service/
│   │   ├── FinanceKnowledgeService.java + impl
│   │   └── upstream/AiRagUpstreamService.java
│   ├── core/tools/
│   │   ├── CreditQuotaTool.java
│   │   ├── RiskRuleValidateTool.java
│   │   └── ProductInfoQueryTool.java
│   ├── entity/
│   │   ├── FinanceKnowledgeFile.java
│   │   ├── FinanceOperateLog.java
│   │   └── FinanceProduct.java
│   ├── mapper/*.java
│   ├── aspect/FinanceLoggerAspect.java + @FinanceLoggerRecord
│   ├── infrastructure/
│   │   ├── handler/FinanceGlobalExceptionHandler.java
│   │   ├── interceptor/JwtTokenInterceptor.java
│   │   ├── interceptor/UserContextHolder.java
│   │   ├── config/WebMvcConfig.java
│   │   ├── properties/JwtProperties.java（可 import ai-rag jar 的）
│   │   └── util/FinanceJwtUtil.java（或直接用 ai-rag jar import）
│   └── enums/FinanceRedisKeyEnum.java
└── src/main/resources/application.yml
```

**后端修改**:
- `pom.xml` — 加 `<module>ai-finance</module>`

**前端新建**:
- `src/api/finance.js`
- `src/views/FinanceKnowledge.vue`
- `src/views/FinanceChat.vue`
- `src/views/FinanceAgent.vue`

**前端修改**:
- `vite.config.js` — 加 `/finance/v1` 代理
- `src/layouts/Layout.vue` — 加 el-sub-menu + import Money + defaultOpeneds
- `src/router/index.js` — 加 3 个路由 children

**参考模板**:
- `ai-agent/.../AiAgentGlobalExceptionHandler.java` → FinanceGlobalExceptionHandler
- `ai-agent/.../JwtTokenInterceptor.java` → JwtTokenInterceptor
- `ai-rag/.../KnowledgeController.java` → FinanceKnowledgeController
- `ai-agent/.../AgentChatController.java` → FinanceAgentController（ReAct + Redis checkpoint 模式）
- `ai-agent/.../RedisSaverConfig.java` → Finance 版本

---

## 验证步骤

1. 根 `mvn compile -DskipTests` — 三模块同时编译通过
2. `ai-finance` 端口 8082 启动成功（Milvus/Redis/DashScope 连接错误不阻塞启动，看日志是否明确）
3. 前端 vite 代理无 8082 连接报错，Layout 侧边栏能看到"金融服务"一级菜单
4. FinanceKnowledge 上传 PDF/Word — Tika 解析 + 分块 + 向量入库成功
5. FinanceChat SSE 对话 — 向量检索 + 重排序 + 流式返回 + 引用溯源
6. FinanceAgent ReAct 对话 — CreditQuotaTool 被调起，HITL 审批弹窗可交互
7. 审计日志 — finance_operate_log 表有记录
8. 鉴权 — 无 JWT 调 `/finance/v1/**` 返回 401
