# 智能知识库问答助手（kb-ai-assistant）

基于 **SpringBoot 微服务架构 + Spring AI Alibaba Agent** 的企业级智能知识库问答系统。系统采用 Agentic RAG（智能体自主检索增强生成）与多智能体编排架构，支持文档向量化入库、多轮记忆对话、SSE 流式输出、对话日志持久化，能够基于私有知识库给出有依据的精准回答。

## 项目简介

本项目将「知识库管理」与「AI 智能体推理」解耦为独立微服务，通过 Spring Cloud Gateway 统一入口、Nacos 做服务发现、Feign 做服务间调用，构建了一套从文档上传、向量化入库到智能问答、对话审计的完整闭环。前端支持多会话管理与历史记录持久化。

核心亮点：

- **Agentic RAG**：Agent 在推理过程中自主决定是否调用知识检索工具，而非机械拼接检索结果，回答更具针对性。
- **多智能体编排**：基于 LLM 的路由 Agent 分析用户意图，智能分发到知识库问答 Agent 或通用闲聊 Agent。
- **SSE 流式输出**：逐 token 推送模型生成内容，首字响应快，体验接近商用产品。
- **多轮记忆**：基于 MemorySaver + RunnableConfig(threadId) 实现会话级上下文记忆，前端按会话隔离历史消息。
- **对话日志持久化**：非流式对话经 kb-service 代理转发并异步写入 MySQL，支持按会话 ID 查询历史对话记录。
- **向量数据全生命周期管理**：文档入库时写入 Redis 向量，删除时通过 StringRedisTemplate 扫描键精确清理，保证业务数据与向量数据一致。
- **工程化治理**：统一响应封装、全局 CORS、请求链路日志、工具调用次数熔断（防止 Agent 死循环）、Knife4j 聚合接口文档。

## 技术栈

| 分类 | 技术 / 组件 | 版本 | 说明 |
| --- | --- | --- | --- |
| 基础框架 | Spring Boot | 3.5.0 | 主框架 |
| 微服务 | Spring Cloud | 2025.0.0 | 适配 Spring Boot 3.5.x |
| 微服务 | Spring Cloud Alibaba | 2025.0.0.0 | Nacos 服务发现 |
| AI 框架 | Spring AI Alibaba | 1.1.2.0 | Agent / Graph / Routing |
| AI 框架 | Spring AI | 1.1.2 | VectorStore / ToolCallback |
| AI 框架 | Spring AI Alibaba Extensions | 1.1.2.1 | 扩展能力 |
| ORM | MyBatis-Plus | 3.5.10 | jsqlparser 独立模块 |
| 网关 | Spring Cloud Gateway | - | 基于 WebFlux |
| 服务调用 | OpenFeign | - | 声明式 HTTP 客户端 |
| 大模型 | DashScope qwen-plus | - | 对话模型 |
| 向量化 | DashScope text-embedding-v3 | - | 文本向量模型 |
| 向量存储 | Redis Stack（RediSearch） | - | 向量相似度检索 |
| 关系数据库 | MySQL | 8.x | 文档元数据 / 对话日志 |
| 注册中心 | Nacos | 2.x | standalone 模式，仅服务发现 |
| 运行环境 | JDK | 21 | 虚拟线程友好 |
| 构建工具 | Maven | 3.9.5 | 多模块管理 |

## 系统架构

### 整体架构

```mermaid
flowchart TB
    Client[前端客户端<br/>多会话管理 + 历史记录]
    Gateway["kb-gateway :8080<br/>Spring Cloud Gateway<br/>路由 / CORS / 请求日志"]
    Service["kb-service :8081<br/>文档管理 + 对话代理 + 日志落库<br/>MyBatis-Plus + Feign"]
    Agent["kb-agent-service :8086<br/>AI 智能体服务<br/>Agent + RAG + 流式"]
    MySQL[("MySQL 8.x<br/>kb_document / kb_chat_log")]
    Redis[("Redis Stack<br/>RediSearch 向量库")]
    Nacos["Nacos 2.x<br/>服务发现"]
    DashScope["DashScope<br/>qwen-plus / text-embedding-v3"]

    Client -->|HTTP / SSE| Gateway
    Gateway -->|"/api/doc/**"| Service
    Gateway -->|"/api/chat/**"| Service
    Gateway -->|"/api/agent/**"| Agent
    Service -->|Feign 对话转发| Agent
    Service -->|Feign 入库| Agent
    Service --> MySQL
    Agent --> Redis
    Agent --> DashScope
    Gateway -.->|注册 / 发现| Nacos
    Service -.->|注册 / 发现| Nacos
    Agent -.->|注册 / 发现| Nacos
```

### 多智能体编排与 Agentic RAG 流程

```mermaid
flowchart LR
    Q[用户问题] --> Router["LlmRoutingAgent<br/>LLM 意图路由"]
    Router -->|知识库相关| QA["knowledge_qa_agent<br/>ReactAgent + 工具"]
    Router -->|通用闲聊| Chat["general_chat_agent<br/>ReactAgent"]
    QA --> Decide{Agent 自主决策<br/>是否检索?}
    Decide -->|需要事实依据| KS["KnowledgeSearchTool<br/>向量检索 topK=5"]
    KS -->|返回文档片段| QA
    Decide -->|无需检索| QA
    QA --> A1[有依据的结构化回答]
    Chat --> A2[通用回答]
```

## 模块说明

项目采用 Maven 多模块管理，共 4 个微服务模块：

### kb-common（公共模块）

提供全系统共享的基础类型，避免模块间重复定义：

- `result/Result`、`result/ResultCode`：统一响应封装与状态码枚举（含 AI_INVOKE_ERROR、VECTOR_STORE_ERROR 等业务码）。
- `dto/`：跨服务传输对象，包括 `ChatRequest`、`ChatResponse`、`IngestRequest`、`IngestResponse`、`DocumentDTO`、`ChatLogDTO`。

### kb-gateway（API 网关，端口 8080）

基于 Spring Cloud Gateway（WebFlux）的统一入口：

- **路由转发**：`/api/doc/**` 和 `/api/chat/**` → kb-service，`/api/agent/**` → kb-agent-service，按 `lb://serviceId` 负载均衡。
- **全局跨域**：`GlobalCorsConfig` 配置 `CorsWebFilter`，允许前端跨域访问。
- **请求日志**：`RequestLogFilter` 全局过滤器，注入 `X-Request-Id` 链路 ID 并记录请求耗时。
- **Knife4j 聚合文档**：`Knife4jGatewayConfig` 手动注册 `/swagger-resources`、`/v3/api-docs/swagger-config` 端点，`WebFluxResourceConfig` 映射 `/webjars/**` 静态资源（适配 WebFlux 与 Knife4j 4.5.0 的兼容问题）。

### kb-service（文档管理 + 对话代理服务，端口 8081）

负责知识库文档的生命周期管理，并作为对话代理层记录日志：

- **文档 CRUD 与分页**：基于 MyBatis-Plus 实现 `KbDocument` 的增删改查与分页。
- **入库编排**：`DocumentServiceImpl.upload()` 先落库 MySQL（状态 PENDING），再通过 Feign 调用 kb-agent-service 的 `/ingest` 接口向量化，成功后回写状态为 INDEXED，失败则为 FAILED。
- **联动清理**：删除文档时同步调用 Agent 服务删除对应向量数据。
- **对话代理与日志落库**：`ChatController` 代理转发非流式对话请求到 kb-agent-service，拿到响应后通过 `ChatLogService` 异步写入 `kb_chat_log` 表（`@Async` + `@EnableAsync`），不阻塞主请求链路。流式对话结束后由前端调用 `/api/chat/stream-log` 保存日志。
- **对话日志查询**：支持按会话 ID 分页查询对话历史（`/api/chat/log`），以及全量日志分页查询（`/api/chat/log/all`）。

### kb-agent-service（AI 智能体服务，端口 8086）

系统的 AI 核心，承载所有 Agent 推理与向量检索逻辑：

- **Agent 装配**（`KbAgentConfig`）：装配 3 个 Agent Bean。
- **知识检索工具**（`KnowledgeSearchTool`）：实现 `BiFunction<KnowledgeSearchInput, ToolContext, String>`，从 Redis 向量库做 topK=5 相似度检索。
- **接口层**（`AgentController`）：5 个 API 端点，覆盖普通对话、流式对话、多智能体路由、知识入库、向量删除。
- **向量数据精准删除**：`deleteVectors` 方法通过 `StringRedisTemplate` 扫描 `kb:doc:*` 键，逐个执行 `JSON.GET` 匹配 `metadata.docId`，找到后批量删除。解决了 RediSearch 索引未包含 docId 字段导致 filterExpression 过滤失效的问题。

## AI 核心能力

### 1. Agentic RAG（智能体自主检索）

`knowledgeQaAgent` 基于 `ReactAgent` 构建，挂载 `KnowledgeSearchTool`（通过 `FunctionToolCallback` 注册）。Agent 在 ReAct 推理循环中**自主判断**当前问题是否需要检索知识库，而非固定先检索后生成，从而避免无关检索带来的噪声与延迟。

```java
ToolCallback knowledgeSearchTool = FunctionToolCallback
        .builder("knowledge_search", new KnowledgeSearchTool(vectorStore))
        .description("在企业知识库中检索与用户问题相关的文档片段...")
        .inputType(KnowledgeSearchInput.class)   // 必须为 record 类型
        .build();

ReactAgent.builder()
        .name("knowledge_qa_agent")
        .model(chatModel)
        .tools(knowledgeSearchTool)
        .systemPrompt(KB_SYSTEM_PROMPT)
        .hooks(ModelCallLimitHook.builder().runLimit(6).build())  // 工具调用熔断
        .saver(new MemorySaver())                                 // 多轮记忆
        .build();
```

### 2. 多智能体编排（LlmRoutingAgent）

`kbRoutingAgent` 由 LLM 分析用户意图，在 `knowledge_qa_agent`（专业知识问答）与 `general_chat_agent`（通用闲聊）间智能路由，实现「专家分工」式编排。

### 3. SSE 流式输出

`agent.stream()` 返回 `Flux<NodeOutput>`，过滤 `StreamingOutput` 且 `OutputType.AGENT_MODEL_STREAMING` 的节点，逐 token 通过 `SseEmitter` 推送，前端可实时渲染打字效果。

### 4. 多轮记忆与防护

- **多轮记忆**：`MemorySaver` + `RunnableConfig(threadId)`，按会话 ID 隔离上下文。
- **工具调用熔断**：`ModelCallLimitHook(runLimit=6)` 限制单轮工具调用上限，防止 Agent 陷入死循环。

### 模型配置

| 能力 | 模型 | 备注 |
| --- | --- | --- |
| 对话 | qwen-plus | temperature=0.3，兼顾效果与稳定性 |
| 向量化 | text-embedding-v3 | 文档切片向量化 |
| 向量检索 | Redis Stack RediSearch | topK=5，similarityThreshold=0.5 |

## API 接口说明

所有接口统一通过网关 `http://localhost:8080` 访问，统一返回 `Result<T>` 结构。

### 文档管理接口（转发至 kb-service）

| 方法 | 路径 | 说明 | 参数 |
| --- | --- | --- | --- |
| GET | `/api/doc/page` | 分页查询文档列表 | `page`（页码，默认 1）、`size`（每页条数，默认 10） |
| POST | `/api/doc` | 上传文档（触发向量化入库） | `title`、`content`（必填）、`source`（可选） |
| GET | `/api/doc/{docId}` | 查询文档详情 | 路径参数 `docId` |
| DELETE | `/api/doc/{docId}` | 删除文档（同步清理向量数据） | 路径参数 `docId` |

### 对话代理接口（转发至 kb-service，自动记录日志）

| 方法 | 路径 | 说明 | 参数 / Body |
| --- | --- | --- | --- |
| POST | `/api/chat` | Agentic RAG 对话（代理 + 异步落库） | Body：`{ "message": "...", "sessionId": "..." }` |
| POST | `/api/chat/multi` | 多智能体路由对话（代理 + 异步落库） | Body：`{ "message": "...", "sessionId": "..." }` |
| POST | `/api/chat/stream-log` | 保存流式对话日志（SSE 结束后调用） | Body：`{ "sessionId": "...", "question": "...", "answer": "..." }` |
| GET | `/api/chat/log` | 按会话 ID 查询对话历史 | `sessionId`（必填）、`current`、`size` |
| GET | `/api/chat/log/all` | 分页查询所有对话日志 | `current`、`size` |

> 说明：非流式对话请调用 `/api/chat`（经 kb-service 代理转发并落库日志），流式对话直连 `/api/agent/chat/stream`（SSE），结束后调 `/api/chat/stream-log` 补录日志。

### AI 智能体接口（转发至 kb-agent-service）

| 方法 | 路径 | 说明 | 参数 / Body |
| --- | --- | --- | --- |
| GET | `/api/agent/chat/stream` | SSE 流式对话（逐 token 推送） | `message`（必填）、`sessionId`（可选） |
| POST | `/api/agent/ingest` | 知识入库（切片 + 向量化写入 Redis） | Body：`{ "docId": "...", "title": "...", "content": "..." }` |
| DELETE | `/api/agent/ingest/{docId}` | 按文档 ID 删除向量数据（扫描键匹配） | 路径参数 `docId` |

> 说明：上传文档时 `kb-service` 会自动调用 `/api/agent/ingest` 完成向量化，通常无需单独调用入库接口。

### 调用示例

```bash
# 1. 上传文档（自动向量化入库）
curl -X POST "http://localhost:8080/api/doc" \
     -G --data-urlencode "title=Spring AI 简介" \
         --data-urlencode "content=Spring AI Alibaba 是面向 Java 开发者的 Agentic AI 框架..."

# 2. 普通对话（经 kb-service 代理，自动落库日志）
curl -X POST "http://localhost:8080/api/chat" \
     -H "Content-Type: application/json" \
     -d '{"message":"Spring AI Alibaba 是什么？"}'

# 3. SSE 流式对话（直连 kb-agent-service）
curl -N "http://localhost:8080/api/agent/chat/stream?message=介绍一下知识库检索流程"

# 4. 多智能体路由对话（经 kb-service 代理）
curl -X POST "http://localhost:8080/api/chat/multi" \
     -H "Content-Type: application/json" \
     -d '{"message":"今天天气怎么样？"}'

# 5. 查询某会话的对话历史
curl "http://localhost:8080/api/chat/log?sessionId=xxx&current=1&size=20"
```

## 快速启动指南

### 环境准备

1. **JDK 21**、**Maven 3.9.5+**、**Docker**、**MySQL 8.x**。
2. **DashScope API Key**：前往[阿里云百炼平台](https://bailian.console.aliyun.com/)开通并获取。

### 启动步骤

**第 1 步：初始化数据库**

```bash
# 登录 MySQL 后执行
mysql -u root -p < sql/init.sql
```

脚本会创建数据库 `kb_ai_assistant` 及 `kb_document`、`kb_chat_log` 两张表，并写入一条示例数据。

**第 2 步：启动 Nacos 与 Redis Stack**

```bash
cd docker
docker-compose up -d
```

将启动 Nacos（8848 端口，standalone 模式）与 Redis Stack（6700 端口映射至容器 6379，含 RediSearch 模块；6379 端口若被 Hyper-V 保留则改用 6700）。

> 注：MySQL 需原生安装并运行于 `127.0.0.1:3306`，数据库名 `kb_ai_assistant`。

**第 3 步：配置环境变量**

```bash
# Windows PowerShell
$env:AI_DASHSCOPE_API_KEY = "你的 DashScope API Key"

# Linux / macOS
export AI_DASHSCOPE_API_KEY=你的 DashScope API Key
```

**第 4 步：构建并依次启动微服务**

```bash
# 根目录编译打包
mvn clean install -DskipTests

# 按顺序启动（各自独立终端）
# 1) 网关
cd kb-gateway && mvn spring-boot:run
# 2) 文档服务
cd kb-service && mvn spring-boot:run
# 3) AI 智能体服务
cd kb-agent-service && mvn spring-boot:run
```

**第 5 步：验证**

访问 `http://localhost:8080/api/doc/page?page=1&size=10` 返回文档列表即说明网关与服务链路正常。

### 启动顺序总览

```
MySQL(原生) ──┐
Nacos(Docker) ─┼─→ kb-gateway ─→ kb-service ─→ kb-agent-service
Redis(Docker)─┘                   (Feign 调用)      (DashScope / Redis 向量库)
```

## 关键技术决策

本项目在落地过程中踩坑并沉淀了以下关键决策，均经过实际验证：

1. **FunctionToolCallback 的 inputType 必须使用 record 类型**
   工具输入参数需定义为 `record`（如 `KnowledgeSearchInput`），不能使用 `String.class`。否则 DashScope function calling 会因 JSON Schema 生成异常返回 400 错误。

2. **RedisVectorStore 必须使用 Jedis 连接工厂**
   Spring AI 的 `RedisVectorStore` 依赖 Jedis 而非默认的 Lettuce，需在 `application.yml` 显式配置 `spring.data.redis.client-type: jedis`，并引入 `commons-pool2` 以启用连接池。

3. **Spring Cloud Gateway 基于 WebFlux，Lombok 需单独引入**
   网关模块不引入 `spring-boot-starter-web`（WebMVC），与 WebFlux 互斥；Lombok 不会被网关 starter 传递，需在 `kb-gateway/pom.xml` 单独声明。

4. **MyBatis-Plus 3.5.10 将 jsqlparser 拆为独立模块**
   分页插件等依赖 JSqlParser 的拦截器，自 3.5.9+ 起将 JSqlParser 拆分为独立模块，需额外引入 `mybatis-plus-jsqlparser` 依赖，否则分页 SQL 解析报错。

5. **RediSearch 未索引 docId 字段，改用 StringRedisTemplate 扫描键删除**
   Spring AI 的 RedisVectorStore 将文档存储为 RedisJSON 格式，但 RediSearch 索引仅包含 `content`（TEXT）和 `embedding`（VECTOR）字段，`docId` 仅存在于 JSON 元数据中未被索引。因此 `filterExpression("docId == 'xxx'")` 永远返回 0 条结果。解决方案：通过 `StringRedisTemplate.keys("kb:doc:*")` 扫描所有向量键，逐个执行 `JSON.GET key $.docId` 匹配后批量删除。

6. **Knife4j 4.5.0 网关 starter 不兼容 Spring Cloud Gateway WebFlux**
   `knife4j-gateway-spring-boot-starter` 4.5.0 的自动配置基于 WebMVC，在 WebFlux 网关下 `/swagger-resources`、`/v3/api-docs/swagger-config` 和 `/webjars/**` 三个端点均返回 404。解决方案：手动创建 `Knife4jGatewayConfig`（注册前两个端点）和 `WebFluxResourceConfig`（映射静态资源）。

7. **对话日志异步落库，不阻塞对话响应**
   对话日志通过 `@Async` + `@EnableAsync` 异步写入 MySQL，主请求链路在 Feign 调用返回后立即响应前端，日志写入失败不影响用户体验。流式对话（SSE）因直连 kb-agent-service，结束后由前端回调 `/api/chat/stream-log` 补录。

8. **工具调用次数熔断防止 Agent 死循环**
   通过 `ModelCallLimitHook(runLimit=6)` 限制单次推理的工具调用上限，避免 Agent 在异常情况下无限调用工具消耗 Token。

## 目录结构

```
kb-ai-assistant/
├── pom.xml                          # 父 POM（统一版本管理）
├── kb-common/                       # 公共模块：Result / DTO
│   └── src/main/java/com/kbai/common/
│       ├── result/Result.java, ResultCode.java
│       └── dto/ChatRequest, ChatResponse, IngestRequest, IngestResponse, DocumentDTO, ChatLogDTO
├── kb-gateway/                      # API 网关 :8080
│   └── src/main/java/com/kbai/gateway/
│       ├── KbGatewayApplication.java
│       ├── config/GlobalCorsConfig.java, Knife4jGatewayConfig.java, WebFluxResourceConfig.java
│       └── filter/RequestLogFilter.java
├── kb-service/                      # 文档管理 + 对话代理 :8081
│   └── src/main/java/com/kbai/service/
│       ├── KbServiceApplication.java           # @EnableAsync
│       ├── controller/DocumentController.java, ChatController.java
│       ├── service/DocumentService.java, impl/DocumentServiceImpl.java
│       │                ChatLogService.java, impl/ChatLogServiceImpl.java
│       ├── entity/KbDocument.java, KbChatLog.java
│       ├── mapper/KbDocumentMapper.java, KbChatLogMapper.java
│       ├── feign/AgentClient.java              # chat / chatMulti / ingest / deleteVectors
│       └── config/MybatisPlusConfig.java, OpenApiConfig.java
├── kb-agent-service/                # AI 智能体服务 :8086
│   └── src/main/java/com/kbai/agent/
│       ├── KbAgentServiceApplication.java
│       ├── config/KbAgentConfig.java            # 3 个 Agent Bean 装配
│       ├── controller/AgentController.java      # 5 个 API 端点 + StringRedisTemplate 删向量
│       └── tool/KnowledgeSearchTool.java, KnowledgeSearchInput.java
├── frontend/index.html              # 前端页面（多会话管理 + 历史记录 + 文件上传）
├── sql/init.sql                     # 数据库初始化脚本（kb_document + kb_chat_log）
└── docker/docker-compose.yml        # Nacos + Redis Stack 编排
```

## 端口一览

| 服务 | 端口 | 说明 |
| --- | --- | --- |
| kb-gateway | 8080 | 统一入口，前端访问地址 |
| kb-service | 8081 | 文档管理 + 对话代理 + 日志服务 |
| kb-agent-service | 8086 | AI 智能体服务 |
| Nacos | 8848 / 9848 | 服务发现控制台 / gRPC |
| MySQL | 3306 | 关系数据库 |
| Redis Stack | 6700 | 向量存储（6379 若被 Hyper-V 保留则改用 6700） |
| Knife4j 聚合文档 | 8080 | http://localhost:8080/doc.html |
| Knife4j - kb-service | 8081 | http://localhost:8081/doc.html |
| Knife4j - kb-agent-service | 8086 | http://localhost:8086/doc.html |

## 前端页面

前端为纯 HTML + JavaScript 单文件（`frontend/index.html`），无需构建工具，浏览器直接打开即可使用。

功能特性：

- **多会话管理**：左侧侧边栏展示会话列表，支持新建 / 切换 / 删除会话，每个会话独立维护消息历史与对话模式。
- **会话持久化**：所有会话数据存储在 `localStorage`，刷新页面不丢失。
- **三种对话模式**：普通对话（Agentic RAG）、流式对话（SSE 打字机效果）、多智能体路由。
- **历史记录查看**：点击状态栏「查看历史记录」弹出弹窗，从 MySQL 查询该会话的全部问答日志。
- **知识库管理**：右侧面板支持手动输入或选择 `.txt` / `.md` 文件入库，文档列表分页展示与删除。
- **自动标题**：会话标题自动取首条用户消息前 20 字。
#   k b - a i - a s s i s t a n t  
 #   k b - a i - a s s i s t a n t  
 #   k b - a i - a s s i s t a n t  
 #   k b - a i - a s s i s t a n t  
 