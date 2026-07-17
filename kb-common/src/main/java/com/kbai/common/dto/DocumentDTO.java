package com.kbai.common.dto;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 知识库文档传输对象
 */
@Data
public class DocumentDTO implements Serializable {

    private Long id;
    private String docId;
    private String title;
    private String content;
    private String source;
    private String status;
    private Integer chunkCount;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
