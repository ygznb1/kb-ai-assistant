package com.kbai.agent.tool;

import org.springframework.ai.tool.annotation.ToolParam;

/**
 * 知识检索工具的输入参数
 */
public record KnowledgeSearchInput(
        @ToolParam(description = "用户的问题或检索关键词") String query
) {
}
