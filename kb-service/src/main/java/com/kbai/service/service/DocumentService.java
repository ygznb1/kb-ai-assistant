package com.kbai.service.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.kbai.common.dto.DocumentDTO;

public interface DocumentService {

    DocumentDTO upload(String title, String content, String source);

    DocumentDTO getByDocId(String docId);

    Page<DocumentDTO> page(long current, long size);

    boolean removeByDocId(String docId);
}
