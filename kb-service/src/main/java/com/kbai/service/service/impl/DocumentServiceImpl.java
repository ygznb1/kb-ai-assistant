package com.kbai.service.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.kbai.common.dto.DocumentDTO;
import com.kbai.common.dto.IngestRequest;
import com.kbai.common.dto.IngestResponse;
import com.kbai.common.result.Result;
import com.kbai.service.entity.KbDocument;
import com.kbai.service.feign.AgentClient;
import com.kbai.service.mapper.KbDocumentMapper;
import com.kbai.service.service.DocumentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * 文档服务实现：保存文档元数据，并通过 Feign 触发 Agent 服务的知识入库。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentServiceImpl implements DocumentService {

    private final KbDocumentMapper documentMapper;
    private final AgentClient agentClient;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DocumentDTO upload(String title, String content, String source) {
        KbDocument doc = new KbDocument();
        doc.setDocId(UUID.randomUUID().toString().replace("-", ""));
        doc.setTitle(title);
        doc.setContent(content);
        doc.setSource(source);
        doc.setStatus("PENDING");
        doc.setChunkCount(0);
        documentMapper.insert(doc);

        // 触发向量化入库
        IngestRequest req = new IngestRequest();
        req.setDocId(doc.getDocId());
        req.setTitle(title);
        req.setContent(content);
        try {
            Result<IngestResponse> resp = agentClient.ingest(req);
            if (resp != null && resp.getData() != null) {
                doc.setStatus("INDEXED");
                doc.setChunkCount(resp.getData().getChunkCount());
            } else {
                doc.setStatus("FAILED");
            }
        } catch (Exception e) {
            log.error("调用 Agent 服务入库失败 docId={}", doc.getDocId(), e);
            doc.setStatus("FAILED");
        }
        documentMapper.updateById(doc);
        return toDTO(doc);
    }

    @Override
    public DocumentDTO getByDocId(String docId) {
        KbDocument doc = documentMapper.selectOne(
                new LambdaQueryWrapper<KbDocument>().eq(KbDocument::getDocId, docId));
        return doc == null ? null : toDTO(doc);
    }

    @Override
    public Page<DocumentDTO> page(long current, long size) {
        Page<KbDocument> p = new Page<>(current, size);
        documentMapper.selectPage(p, new LambdaQueryWrapper<KbDocument>().orderByDesc(KbDocument::getCreateTime));
        Page<DocumentDTO> result = new Page<>(p.getCurrent(), p.getSize(), p.getTotal());
        result.setRecords(p.getRecords().stream().map(this::toDTO).toList());
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean removeByDocId(String docId) {
        KbDocument doc = documentMapper.selectOne(
                new LambdaQueryWrapper<KbDocument>().eq(KbDocument::getDocId, docId));
        if (doc == null) {
            return false;
        }
        // 尽力删除向量数据（失败不影响业务删除）
        try {
            agentClient.deleteVectors(docId);
        } catch (Exception e) {
            log.warn("删除向量数据失败 docId={}：{}", docId, e.getMessage());
        }
        return documentMapper.deleteById(doc.getId()) > 0;
    }

    private DocumentDTO toDTO(KbDocument doc) {
        DocumentDTO dto = new DocumentDTO();
        BeanUtils.copyProperties(doc, dto);
        return dto;
    }
}
