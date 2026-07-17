package com.kbai.common.dto;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 对话日志传输对象
 */
@Data
public class ChatLogDTO implements Serializable {

    private Long id;
    private String sessionId;
    private String question;
    private String answer;
    private String route;
    private LocalDateTime createTime;
}
