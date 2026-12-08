package com.nbagm.service;

import com.nbagm.entity.StoredFile;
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

    /** 이미지를 저장소에 저장하고, 아직 DB에 저장하지 않은 메타데이터를 돌려준다. */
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
        // 클라이언트가 보낸 Content-Type은 바꿔 보낼 수 있어서 파일 내용으로 형식을 판단한다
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

    // 헤더만 이미지처럼 꾸민 파일을 막기 위해 실제로 이미지로 읽히는지 확인한다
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

    // 원래 이름은 기록용으로만 쓴다. 경로 부분을 떼고 길이를 제한한다.
    private static String originalName(String filename) {
        String name = StringUtils.getFilename(StringUtils.cleanPath(String.valueOf(filename)));
        if (!StringUtils.hasText(name) || "null".equals(name)) {
            return "logo";
        }
        // 다운로드 응답 헤더에 들어가므로 줄바꿈 같은 제어 문자와 따옴표는 바꿔 둔다
        name = name.replaceAll("[\\p{Cntrl}\"\\\\]", "_");
        return name.length() > 255 ? name.substring(name.length() - 255) : name;
    }
}
