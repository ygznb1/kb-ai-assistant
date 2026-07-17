package com.kbai.agent.controller;

import com.alibaba.cloud.ai.graph.NodeOutput;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.agent.flow.agent.LlmRoutingAgent;
import com.alibaba.cloud.ai.graph.streaming.OutputType;
import com.alibaba.cloud.ai.graph.streaming.StreamingOutput;
import com.kbai.common.dto.ChatRequest;
import com.kbai.common.dto.ChatResponse;
import com.kbai.common.dto.IngestRequest;
import com.kbai.common.dto.IngestResponse;
import com.kbai.common.result.Result;
import com.kbai.common.result.ResultCode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.document.Document;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Agent 服务接口
 */
@Slf4j
@Tag(name = "AI 智能体", description = "Agentic RAG 对话、SSE 流式、多智能体路由、知识入库")
@RestController
@RequestMapping("/api/agent")
@RequiredArgsConstructor
public class AgentController {

    private final ReactAgent knowledgeQaAgent;
    private final LlmRoutingAgent kbRoutingAgent;
    private final VectorStore vectorStore;
    private final StringRedisTemplate redisTemplate;

    /**
     * 普通对话（非流式）：直接走知识库问答 Agent（Agentic RAG）
     */
    @Operation(summary = "Agentic RAG 对话", description = "ReactAgent 自主决定是否调用知识检索工具，返回完整回答")
    @PostMapping("/chat")
    public Result<ChatResponse> chat(@Valid @RequestBody ChatRequest request) {
        String sessionId = resolveSessionId(request.getSessionId());
        RunnableConfig config = RunnableConfig.builder().threadId(sessionId).build();
        try {
            AssistantMessage message = knowledgeQaAgent.call(request.getMessage(), config);
            return Result.success(new ChatResponse(sessionId, "KNOWLEDGE_QA", message.getText()));
        } catch (Exception e) {
            log.error("Agent 调用失败", e);
            return Result.error(ResultCode.AI_INVOKE_ERROR, e.getMessage());
        }
    }

    /**
     * 流式对话（SSE）：逐 token 推送模型输出
     */
    @Operation(summary = "SSE 流式对话", description = "通过 Server-Sent Events 逐 token 推送 AI 回复")
    @GetMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter chatStream(@Parameter(description = "用户提问内容", required = true) @RequestParam String message,
                                 @Parameter(description = "会话ID（可选）") @RequestParam(required = false) String sessionId) {
        SseEmitter emitter = new SseEmitter(0L);
        String sid = resolveSessionId(sessionId);
        RunnableConfig config = RunnableConfig.builder().threadId(sid).build();
        try {
            knowledgeQaAgent.stream(message, config).subscribe(
                    output -> pushStreamingDelta(emitter, output),
                    emitter::completeWithError,
                    emitter::complete
            );
        } catch (Exception e) {
            log.error("Agent 流式调用失败", e);
            emitter.completeWithError(e);
        }
        return emitter;
    }

    /**
     * 多智能体对话：经 LlmRoutingAgent 智能路由到知识库 Agent 或闲聊 Agent
     */
    @Operation(summary = "多智能体路由对话", description = "LlmRoutingAgent 根据 LLM 分析意图，自动路由到知识库 Agent 或通用闲聊 Agent")
    @PostMapping("/chat/multi")
    public Result<ChatResponse> chatMulti(@Valid @RequestBody ChatRequest request) {
        String sessionId = resolveSessionId(request.getSessionId());
        RunnableConfig config = RunnableConfig.builder().threadId(sessionId).build();
        try {
            Optional<OverAllState> result = kbRoutingAgent.invoke(request.getMessage(), config);
            String answer = result.flatMap(this::extractLastAnswer).orElse("");
            return Result.success(new ChatResponse(sessionId, "ROUTED", answer));
        } catch (Exception e) {
            log.error("多智能体调用失败", e);
            return Result.error(ResultCode.AI_INVOKE_ERROR, e.getMessage());
        }
    }

    /**
     * 知识入库：将文档切片并向量化写入 Redis 向量库
     */
    @Operation(summary = "知识入库", description = "将文档切片并向量化写入 Redis 向量库，供 Agent 检索")
    @PostMapping("/ingest")
    public Result<IngestResponse> ingest(@Valid @RequestBody IngestRequest request) {
        try {
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("docId", request.getDocId());
            if (request.getTitle() != null) {
                metadata.put("title", request.getTitle());
            }
            Document document = new Document(request.getContent(), metadata);
            TokenTextSplitter splitter = new TokenTextSplitter();
            List<Document> chunks = splitter.apply(List.of(document));
            vectorStore.add(chunks);
            log.info("知识入库完成 docId={}，切片数={}", request.getDocId(), chunks.size());
            return Result.success(new IngestResponse(request.getDocId(), chunks.size()));
        } catch (Exception e) {
            log.error("知识入库失败 docId={}", request.getDocId(), e);
            return Result.error(ResultCode.VECTOR_STORE_ERROR, e.getMessage());
        }
    }

    /**
     * 按文档ID删除向量数据
     */
    @Operation(summary = "删除向量数据", description = "根据文档ID删除 Redis 中的所有关联向量（直接扫描键匹配 metadata.docId）")
    @DeleteMapping("/ingest/{docId}")
    public Result<Void> deleteVectors(@Parameter(description = "文档ID", required = true) @PathVariable String docId) {
        try {
            // Redis 向量数据以 RedisJSON 格式存储，docId 字段未被 RediSearch 索引，
            // filterExpression 无法命中，改为直接扫描 kb:doc:* 键并逐个匹配 JSON 中的 docId
            Set<String> keys = redisTemplate.keys("kb:doc:*");
            if (keys == null || keys.isEmpty()) {
                log.info("未找到向量数据 docId={}", docId);
                return Result.success();
            }
            List<String> toDelete = new ArrayList<>();
            for (String key : keys) {
                String docIdJson = redisTemplate.execute((RedisCallback<String>) connection -> {
                    Object result = connection.execute("JSON.GET",
                            key.getBytes(StandardCharsets.UTF_8),
                            "$.docId".getBytes(StandardCharsets.UTF_8));
                    if (result == null) return null;
                    if (result instanceof byte[] bytes) return new String(bytes, StandardCharsets.UTF_8);
                    return result.toString();
                });
                // JSON.GET 返回格式为 ["docId_value"]，用 contains 匹配即可
                if (docIdJson != null && docIdJson.contains(docId)) {
                    toDelete.add(key);
                }
            }
            if (!toDelete.isEmpty()) {
                redisTemplate.delete(toDelete);
            }
            log.info("删除向量数据 docId={}，删除条数={}", docId, toDelete.size());
        } catch (Exception e) {
            log.warn("删除向量数据失败 docId={}：{}", docId, e.getMessage());
        }
        return Result.success();
    }

    // ------------------------- 私有方法 -------------------------

    private void pushStreamingDelta(SseEmitter emitter, NodeOutput output) {
        if (!(output instanceof StreamingOutput<?> streaming)) {
            return;
        }
        if (streaming.getOutputType() != OutputType.AGENT_MODEL_STREAMING) {
            return;
        }
        if (streaming.message() instanceof AssistantMessage am) {
            String text = am.getText();
            if (text != null && !text.isEmpty()) {
                try {
                    emitter.send(Map.of("delta", text));
                } catch (Exception e) {
                    log.warn("SSE 推送失败：{}", e.getMessage());
                }
            }
        }
    }

    private Optional<String> extractLastAnswer(OverAllState state) {
        AtomicReference<Optional<String>> ref = new AtomicReference<>(Optional.empty());
        state.value("messages").ifPresent(o -> {
            if (o instanceof List<?> messages) {
                for (int i = messages.size() - 1; i >= 0; i--) {
                    if (messages.get(i) instanceof AssistantMessage am
                            && am.getText() != null && !am.getText().isBlank()) {
                        ref.set(Optional.of(am.getText()));
                        break;
                    }
                }
            }
        });
        return ref.get();
    }

    private String resolveSessionId(String sessionId) {
        return (sessionId == null || sessionId.isBlank())
                ? UUID.randomUUID().toString().replace("-", "")
                : sessionId;
    }
}
