package com.kbai.agent.tool;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;

import java.util.List;
import java.util.function.BiFunction;
import java.util.stream.Collectors;

/**
 * 知识库检索工具（Agentic RAG）：
 * Agent 在推理过程中自主决定是否调用本工具，从向量库检索与问题相关的文档片段。
 */
public class KnowledgeSearchTool implements BiFunction<KnowledgeSearchInput, ToolContext, String> {

    private static final int TOP_K = 5;
    private final VectorStore vectorStore;

    public KnowledgeSearchTool(VectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    @Override
    public String apply(KnowledgeSearchInput input, ToolContext toolContext) {
        String query = input.query();
        List<Document> docs = vectorStore.similaritySearch(
                SearchRequest.builder()
                        .query(query)
                        .topK(TOP_K)
                        .similarityThreshold(0.5)
                        .build());

        if (docs == null || docs.isEmpty()) {
            return "未在知识库中检索到相关内容。";
        }
        return docs.stream()
                .map(d -> "- " + d.getText())
                .collect(Collectors.joining("\n"));
    }
}
