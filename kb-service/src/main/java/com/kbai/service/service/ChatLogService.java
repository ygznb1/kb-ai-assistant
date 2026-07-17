package com.kbai.service.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.kbai.common.dto.ChatLogDTO;

public interface ChatLogService {

    /**
     * 保存对话日志
     */
    void save(String sessionId, String question, String answer, String route);

    /**
     * 按会话ID查询对话历史
     */
    Page<ChatLogDTO> pageBySessionId(String sessionId, long current, long size);

    /**
     * 分页查询所有对话日志
     */
    Page<ChatLogDTO> page(long current, long size);
}
