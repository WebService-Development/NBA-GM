package com.nbagm.service;

import java.nio.file.Path;

public record LogoFile(Path path, String storedName, String originalName, String contentType, long size) {}
