package com.kbai.common.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;

/**
 * AI 对话请求
 */
@Data
public class ChatRequest implements Serializable {

    /**
     * 会话ID，用于维护多轮对话记忆（为空则新建）
     */
    private String sessionId;

    /**
     * 用户提问内容
     */
    @NotBlank(message = "提问内容不能为空")
    private String message;
}
