package com.kbai.service.feign;

import com.kbai.common.dto.ChatRequest;
import com.kbai.common.dto.ChatResponse;
import com.kbai.common.dto.IngestRequest;
import com.kbai.common.dto.IngestResponse;
import com.kbai.common.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * 调用 kb-agent-service 的 Feign 客户端
 */
@FeignClient(name = "kb-agent-service", path = "/api/agent")
public interface AgentClient {

    /**
     * Agentic RAG 对话
     */
    @PostMapping("/chat")
    Result<ChatResponse> chat(@RequestBody ChatRequest request);

    /**
     * 多智能体路由对话
     */
    @PostMapping("/chat/multi")
    Result<ChatResponse> chatMulti(@RequestBody ChatRequest request);

    /**
     * 知识入库：将文档内容切片并向量化写入向量库
     */
    @PostMapping("/ingest")
    Result<IngestResponse> ingest(@RequestBody IngestRequest request);

    /**
     * 按文档ID删除向量数据
     */
    @DeleteMapping("/ingest/{docId}")
    Result<Void> deleteVectors(@PathVariable("docId") String docId);
}
