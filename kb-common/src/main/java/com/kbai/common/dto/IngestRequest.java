package com.kbai.common.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;

/**
 * 知识入库请求：由 kb-service 调用，将文档内容切片并向量化写入向量库
 */
@Data
public class IngestRequest implements Serializable {

    /**
     * 业务文档ID（与 MySQL 关联）
     */
    @NotBlank
    private String docId;

    /**
     * 文档标题
     */
    private String title;

    /**
     * 文档正文内容
     */
    @NotBlank
    private String content;
}
