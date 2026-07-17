package com.kbai.service.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.kbai.common.dto.ChatLogDTO;
import com.kbai.common.dto.ChatRequest;
import com.kbai.common.dto.ChatResponse;
import com.kbai.common.result.Result;
import com.kbai.service.feign.AgentClient;
import com.kbai.service.service.ChatLogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

/**
 * 对话接口：代理 kb-agent-service 的对话请求，并记录对话日志到 MySQL
 */
@Slf4j
@Tag(name = "对话管理", description = "对话代理 + 对话日志查询")
@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {

    private final AgentClient agentClient;
    private final ChatLogService chatLogService;

    /**
     * Agentic RAG 对话（代理 kb-agent-service，同时记录日志）
     */
    @Operation(summary = "Agentic RAG 对话", description = "代理调用 kb-agent-service 进行对话，并将问答记录写入 kb_chat_log")
    @PostMapping
    public Result<ChatResponse> chat(@Valid @RequestBody ChatRequest request) {
        Result<ChatResponse> result = agentClient.chat(request);
        if (result.getCode() == 200 && result.getData() != null) {
            chatLogService.save(
                    result.getData().getSessionId(),
                    request.getMessage(),
                    result.getData().getAnswer(),
                    result.getData().getRoute()
            );
        }
        return result;
    }

    /**
     * 多智能体路由对话（代理 kb-agent-service，同时记录日志）
     */
    @Operation(summary = "多智能体路由对话", description = "代理调用 kb-agent-service 的多智能体路由对话，并记录日志")
    @PostMapping("/multi")
    public Result<ChatResponse> chatMulti(@Valid @RequestBody ChatRequest request) {
        Result<ChatResponse> result = agentClient.chatMulti(request);
        if (result.getCode() == 200 && result.getData() != null) {
            chatLogService.save(
                    result.getData().getSessionId(),
                    request.getMessage(),
                    result.getData().getAnswer(),
                    result.getData().getRoute()
            );
        }
        return result;
    }

    /**
     * 保存流式对话日志（前端在 SSE 完成后调用）
     */
    @Operation(summary = "保存流式对话日志", description = "SSE 流式对话结束后，前端调用此接口保存对话记录")
    @PostMapping("/stream-log")
    public Result<Void> saveStreamLog(@RequestBody StreamLogRequest req) {
        chatLogService.save(req.sessionId, req.question, req.answer, "KNOWLEDGE_QA");
        return Result.success();
    }

    /**
     * 按会话ID查询对话历史
     */
    @Operation(summary = "查询会话对话历史", description = "按 sessionId 分页查询该会话的问答记录")
    @GetMapping("/log")
    public Result<Page<ChatLogDTO>> logBySession(
            @Parameter(description = "会话ID", required = true) @RequestParam String sessionId,
            @Parameter(description = "当前页码") @RequestParam(defaultValue = "1") long current,
            @Parameter(description = "每页条数") @RequestParam(defaultValue = "20") long size) {
        return Result.success(chatLogService.pageBySessionId(sessionId, current, size));
    }

    /**
     * 分页查询所有对话日志
     */
    @Operation(summary = "查询所有对话日志", description = "分页查询全部对话记录，按时间倒序")
    @GetMapping("/log/all")
    public Result<Page<ChatLogDTO>> logAll(
            @Parameter(description = "当前页码") @RequestParam(defaultValue = "1") long current,
            @Parameter(description = "每页条数") @RequestParam(defaultValue = "20") long size) {
        return Result.success(chatLogService.page(current, size));
    }

    /**
     * 流式日志保存请求体
     */
    @lombok.Data
    public static class StreamLogRequest {
        public String sessionId;
        public String question;
        public String answer;
    }
}
