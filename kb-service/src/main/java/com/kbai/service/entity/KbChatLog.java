package com.kbai.service.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 对话日志实体
 */
@Data
@TableName("kb_chat_log")
public class KbChatLog implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String sessionId;

    private String question;

    private String answer;

    /**
     * 路由结果：KNOWLEDGE_QA / GENERAL_CHAT / ROUTED
     */
    private String route;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
