package com.kbai.agent.config;

import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.agent.flow.agent.LlmRoutingAgent;
import com.alibaba.cloud.ai.graph.agent.hook.modelcalllimit.ModelCallLimitHook;
import com.alibaba.cloud.ai.graph.checkpoint.savers.MemorySaver;
import com.kbai.agent.tool.KnowledgeSearchInput;
import com.kbai.agent.tool.KnowledgeSearchTool;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Agent 装配：
 * - knowledgeQaAgent：知识库问答 Agent，挂载检索工具（Agentic RAG），是核心推理单元
 * - generalChatAgent：通用闲聊 Agent
 * - kbRoutingAgent：基于 LLM 的路由 Agent，按用户意图在上述两个专家 Agent 间智能路由
 */
@Configuration
public class KbAgentConfig {

    private static final String KB_SYSTEM_PROMPT = """
            你是「智能知识库问答助手」，服务于企业内部知识检索场景。

            工作原则：
            1. 当用户提问涉及知识库中的内容（产品资料、技术文档、规章制度等）时，必须先调用 knowledge_search 工具检索相关文档片段，再基于检索结果作答。
            2. 回答必须基于检索到的事实，不要编造；若检索结果为空或无关，请如实告知用户并建议其补充知识库。
            3. 回答时请在末尾标注信息来源（所依据的文档片段序号）。
            4. 对于与知识库无关的闲聊或通用问题，可直接作答，无需调用工具。
            5. 保持专业、简洁、有条理。
            """;

    /**
     * 知识库问答 Agent（Agentic RAG）
     */
    @Bean
    public ReactAgent knowledgeQaAgent(ChatModel chatModel, VectorStore vectorStore) {
        ToolCallback knowledgeSearchTool = FunctionToolCallback
                .builder("knowledge_search", new KnowledgeSearchTool(vectorStore))
                .description("在企业知识库中检索与用户问题相关的文档片段。当用户提问涉及知识库内容、产品文档、技术资料等需要事实依据时调用。")
                .inputType(KnowledgeSearchInput.class)
                .build();

        return ReactAgent.builder()
                .name("knowledge_qa_agent")
                .description("擅长基于企业知识库回答专业问题，能检索文档片段并给出有依据的答案。")
                .model(chatModel)
                .tools(knowledgeSearchTool)
                .systemPrompt(KB_SYSTEM_PROMPT)
                .hooks(ModelCallLimitHook.builder().runLimit(6).build())
                .saver(new MemorySaver())
                .build();
    }

    /**
     * 通用闲聊 Agent
     */
    @Bean
    public ReactAgent generalChatAgent(ChatModel chatModel) {
        return ReactAgent.builder()
                .name("general_chat_agent")
                .description("擅长闲聊、通用问答与日常对话，不依赖知识库。")
                .model(chatModel)
                .systemPrompt("你是一个友好的通用助手，负责处理闲聊和与知识库无关的通用问题。")
                .saver(new MemorySaver())
                .build();
    }

    /**
     * 路由 Agent：由 LLM 分析用户意图，选择 knowledge_qa_agent 或 general_chat_agent 处理
     */
    @Bean
    public LlmRoutingAgent kbRoutingAgent(ChatModel chatModel,
                                         ReactAgent knowledgeQaAgent,
                                         ReactAgent generalChatAgent) {
        return LlmRoutingAgent.builder()
                .name("kb_routing_agent")
                .description("根据用户问题智能路由到合适的专家 Agent：知识库问答走 knowledge_qa_agent，通用闲聊走 general_chat_agent")
                .model(chatModel)
                .subAgents(List.of(knowledgeQaAgent, generalChatAgent))
                .build();
    }
}
