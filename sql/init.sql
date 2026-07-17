-- 智能知识库问答助手 - MySQL 初始化脚本
-- 数据库：kb_ai_assistant

CREATE DATABASE IF NOT EXISTS `kb_ai_assistant` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE `kb_ai_assistant`;

-- ----------------------------
-- 知识库文档表
-- ----------------------------
DROP TABLE IF EXISTS `kb_document`;
CREATE TABLE `kb_document` (
  `id`           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `doc_id`       VARCHAR(64)  NOT NULL COMMENT '业务文档ID（UUID，与向量库关联）',
  `title`        VARCHAR(255) NOT NULL COMMENT '文档标题',
  `content`      LONGTEXT     NOT NULL COMMENT '文档原始内容',
  `source`       VARCHAR(255) DEFAULT NULL COMMENT '文档来源（文件名/URL）',
  `status`       VARCHAR(32)  NOT NULL DEFAULT 'PENDING' COMMENT '处理状态：PENDING/INDEXED/FAILED',
  `chunk_count`  INT          NOT NULL DEFAULT 0 COMMENT '切片数量',
  `create_time`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_doc_id` (`doc_id`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='知识库文档';

-- ----------------------------
-- 对话日志表（记录问答历史，便于审计与分析）
-- ----------------------------
DROP TABLE IF EXISTS `kb_chat_log`;
CREATE TABLE `kb_chat_log` (
  `id`           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `session_id`   VARCHAR(64)  NOT NULL COMMENT '会话ID（threadId）',
  `question`     TEXT         NOT NULL COMMENT '用户提问',
  `answer`      TEXT          DEFAULT NULL COMMENT 'AI回答',
  `route`        VARCHAR(32)  DEFAULT NULL COMMENT '路由结果：KNOWLEDGE_QA / GENERAL_CHAT',
  `create_time`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_session` (`session_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='对话日志';

-- ----------------------------
-- 初始示例数据
-- ----------------------------
INSERT INTO `kb_document` (`doc_id`, `title`, `content`, `source`, `status`, `chunk_count`) VALUES
('demo-0001', 'Spring AI Alibaba 简介', 'Spring AI Alibaba 是面向 Java 开发者的 Agentic AI 框架，基于 DAG Graph 核心概念，可轻松实现单 Agent、多 Agent 与复杂工作流编排。当前推荐版本为 1.1.2.0，对应 Spring Boot 3.5.x。', 'manual', 'PENDING', 0);
