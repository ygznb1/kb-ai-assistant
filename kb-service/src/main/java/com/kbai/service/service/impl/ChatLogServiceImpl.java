package com.kbai.service.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.kbai.common.dto.ChatLogDTO;
import com.kbai.service.entity.KbChatLog;
import com.kbai.service.mapper.KbChatLogMapper;
import com.kbai.service.service.ChatLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * 对话日志服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChatLogServiceImpl implements ChatLogService {

    private final KbChatLogMapper chatLogMapper;

    @Async
    @Override
    public void save(String sessionId, String question, String answer, String route) {
        try {
            KbChatLog chatLog = new KbChatLog();
            chatLog.setSessionId(sessionId);
            chatLog.setQuestion(question);
            chatLog.setAnswer(answer);
            chatLog.setRoute(route);
            chatLogMapper.insert(chatLog);
            log.info("对话日志已保存 sessionId={}", sessionId);
        } catch (Exception e) {
            log.warn("保存对话日志失败 sessionId={}：{}", sessionId, e.getMessage());
        }
    }

    @Override
    public Page<ChatLogDTO> pageBySessionId(String sessionId, long current, long size) {
        Page<KbChatLog> p = new Page<>(current, size);
        chatLogMapper.selectPage(p, new LambdaQueryWrapper<KbChatLog>()
                .eq(KbChatLog::getSessionId, sessionId)
                .orderByAsc(KbChatLog::getCreateTime));
        Page<ChatLogDTO> result = new Page<>(p.getCurrent(), p.getSize(), p.getTotal());
        result.setRecords(p.getRecords().stream().map(this::toDTO).toList());
        return result;
    }

    @Override
    public Page<ChatLogDTO> page(long current, long size) {
        Page<KbChatLog> p = new Page<>(current, size);
        chatLogMapper.selectPage(p, new LambdaQueryWrapper<KbChatLog>()
                .orderByDesc(KbChatLog::getCreateTime));
        Page<ChatLogDTO> result = new Page<>(p.getCurrent(), p.getSize(), p.getTotal());
        result.setRecords(p.getRecords().stream().map(this::toDTO).toList());
        return result;
    }

    private ChatLogDTO toDTO(KbChatLog entity) {
        ChatLogDTO dto = new ChatLogDTO();
        BeanUtils.copyProperties(entity, dto);
        return dto;
    }
}
