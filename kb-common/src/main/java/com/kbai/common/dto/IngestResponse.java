package com.kbai.common.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 知识入库响应
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class IngestResponse implements Serializable {

    private String docId;

    /**
     * 实际写入向量库的切片数量
     */
    private Integer chunkCount;
}
