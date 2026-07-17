package com.kbai.service.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.kbai.common.dto.DocumentDTO;
import com.kbai.common.result.Result;
import com.kbai.service.service.DocumentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 知识库文档管理接口
 */
@Tag(name = "文档管理", description = "文档 CRUD、分页查询、上传触发向量化入库")
@RestController
@RequestMapping("/api/doc")
@RequiredArgsConstructor
public class DocumentController {

    private final DocumentService documentService;

    /**
     * 上传文档（触发向量化入库）
     */
    @Operation(summary = "上传文档", description = "上传文档内容，同时通过 Feign 调用 kb-agent-service 进行向量化入库")
    @PostMapping
    public Result<DocumentDTO> upload(@Parameter(description = "文档标题", required = true) @RequestParam @NotBlank String title,
                                     @Parameter(description = "文档正文内容", required = true) @RequestParam @NotBlank String content,
                                     @Parameter(description = "来源（可选）") @RequestParam(required = false) String source) {
        return Result.success(documentService.upload(title, content, source));
    }

    /**
     * 查询文档详情
     */
    @Operation(summary = "查询文档详情", description = "根据 docId 查询单个文档信息")
    @GetMapping("/{docId}")
    public Result<DocumentDTO> get(@Parameter(description = "文档ID", required = true) @PathVariable String docId) {
        DocumentDTO dto = documentService.getByDocId(docId);
        return dto == null ? Result.error(com.kbai.common.result.ResultCode.NOT_FOUND) : Result.success(dto);
    }

    /**
     * 分页查询文档列表
     */
    @Operation(summary = "分页查询文档列表", description = "分页返回所有文档记录")
    @GetMapping("/page")
    public Result<Page<DocumentDTO>> page(@Parameter(description = "当前页码") @RequestParam(defaultValue = "1") long current,
                                          @Parameter(description = "每页条数") @RequestParam(defaultValue = "10") long size) {
        return Result.success(documentService.page(current, size));
    }

    /**
     * 删除文档（同时清理向量数据）
     */
    @Operation(summary = "删除文档", description = "删除文档记录，同时清理 Redis 中的向量数据")
    @DeleteMapping("/{docId}")
    public Result<Void> delete(@Parameter(description = "文档ID", required = true) @PathVariable String docId) {
        return documentService.removeByDocId(docId) ? Result.success() : Result.error(com.kbai.common.result.ResultCode.NOT_FOUND);
    }
}
