package com.nbagm.controller;

import com.nbagm.service.LogoFile;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.context.request.WebRequest;

public final class LogoResponses {
    private LogoResponses() {}

    public static ResponseEntity<Resource> of(LogoFile logo, boolean download, WebRequest request) {
        String etag = "\"" + logo.storedName() + "\"";
        if (request.checkNotModified(etag)) {
            return ResponseEntity.status(HttpStatus.NOT_MODIFIED)
                    .cacheControl(CacheControl.noCache())
                    .eTag(etag)
                    .build();
        }
        ContentDisposition.Builder builder = download ? ContentDisposition.attachment() : ContentDisposition.inline();
        String name = logo.originalName();
        ContentDisposition disposition = (StandardCharsets.US_ASCII.newEncoder().canEncode(name)
                ? builder.filename(name)
                : builder.filename(name, StandardCharsets.UTF_8)).build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(logo.contentType()))
                .contentLength(logo.size())
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .cacheControl(CacheControl.noCache())
                .eTag(etag)
                .body(new FileSystemResource(logo.path()));
    }
}
