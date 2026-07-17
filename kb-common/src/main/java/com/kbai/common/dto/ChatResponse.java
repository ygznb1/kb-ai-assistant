package com.kbai.common.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * AI 对话响应
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ChatResponse implements Serializable {

    /**
     * 会话ID
     */
    private String sessionId;

    /**
     * 路由结果：KNOWLEDGE_QA / GENERAL_CHAT
     */
    private String route;

    /**
     * AI 回答内容
     */
    private String answer;
}
