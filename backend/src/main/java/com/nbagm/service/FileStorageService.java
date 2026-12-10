package com.nbagm.service;

import com.nbagm.entity.StoredFile;
import com.nbagm.exception.NotFoundException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class FileStorageService {
    private static final Logger log = LoggerFactory.getLogger(FileStorageService.class);
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};

    private final Path root;

    public FileStorageService(@Value("${app.upload.dir}") String uploadDir) {
        this.root = Path.of(uploadDir).toAbsolutePath().normalize();
        log.info("업로드 파일 저장 폴더: {}", root);
    }

    public StoredFile storeImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "파일을 첨부해 주세요.");
        }
        return storeImage(file.getOriginalFilename(), readAll(file));
    }

    public StoredFile storeImage(String originalFilename, byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "파일을 첨부해 주세요.");
        }
        String contentType;
        String extension;
        if (startsWith(bytes, PNG)) {
            contentType = "image/png";
            extension = ".png";
        } else if (startsWith(bytes, JPEG)) {
            contentType = "image/jpeg";
            extension = ".jpg";
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "PNG 또는 JPG 이미지만 올릴 수 있습니다.");
        }
        if (!isDecodableImage(bytes)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "PNG 또는 JPG 이미지만 올릴 수 있습니다.");
        }

        String storedName = UUID.randomUUID() + extension;
        try {
            Files.createDirectories(root);
            Files.write(root.resolve(storedName), bytes);
        } catch (IOException e) {
            throw new UncheckedIOException("파일을 저장하지 못했습니다.", e);
        }
        return new StoredFile(originalName(originalFilename), storedName, contentType, bytes.length);
    }

    public void delete(String storedName) {
        try {
            Files.deleteIfExists(pathOf(storedName));
        } catch (IOException e) {
            throw new UncheckedIOException("파일을 삭제하지 못했습니다.", e);
        }
    }

    public LogoFile open(StoredFile file) {
        Path path = pathOf(file.getStoredName());
        if (!Files.isReadable(path)) {
            throw new NotFoundException("로고 파일을 찾을 수 없습니다.");
        }
        return new LogoFile(path, file.getStoredName(), file.getOriginalName(), file.getContentType(), file.getSize());
    }

    public void deleteAfterCommit(String storedName) {
        deleteWhen(storedName, true);
    }

    public void deleteOnRollback(String storedName) {
        deleteWhen(storedName, false);
    }

    private void deleteWhen(String storedName, boolean committed) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if ((status == STATUS_COMMITTED) != committed) return;
                try {
                    delete(storedName);
                } catch (RuntimeException e) {
                    log.warn("저장소 파일을 정리하지 못했습니다: {}", e.getMessage());
                }
            }
        });
    }

    public Path pathOf(String storedName) {
        Path path = root.resolve(storedName).normalize();
        if (!path.getParent().equals(root)) {
            throw new IllegalArgumentException("저장소 밖의 경로입니다: " + storedName);
        }
        return path;
    }

    private static byte[] readAll(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static boolean isDecodableImage(byte[] bytes) {
        try {
            return ImageIO.read(new ByteArrayInputStream(bytes)) != null;
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    private static boolean startsWith(byte[] data, byte[] prefix) {
        return data.length >= prefix.length && Arrays.equals(data, 0, prefix.length, prefix, 0, prefix.length);
    }

    private static String originalName(String filename) {
        String name = StringUtils.getFilename(StringUtils.cleanPath(String.valueOf(filename)));
        if (!StringUtils.hasText(name) || "null".equals(name)) {
            return "logo";
        }
        name = name.replaceAll("[\\p{Cntrl}\"\\\\]", "_");
        return name.length() > 255 ? name.substring(name.length() - 255) : name;
    }
}
