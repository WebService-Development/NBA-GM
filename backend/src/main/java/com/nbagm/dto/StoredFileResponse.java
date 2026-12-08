package com.nbagm.dto;

import com.nbagm.entity.StoredFile;
import java.time.Instant;

public record StoredFileResponse(Long id, String originalName, String contentType, long size, Instant uploadedAt) {
    public static StoredFileResponse from(StoredFile file) {
        return new StoredFileResponse(file.getId(), file.getOriginalName(), file.getContentType(),
                file.getSize(), file.getUploadedAt());
    }
}
