package com.nbagm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nbagm.entity.StoredFile;
import com.nbagm.entity.Team;
import com.nbagm.repository.StoredFileRepository;
import com.nbagm.repository.TeamRepository;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import javax.imageio.ImageIO;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.support.TransactionTemplate;

// 업로드 후 커밋 시점의 파일 정리까지 확인해야 해서 @Transactional 없이 실행하고 직접 정리한다
@SpringBootTest
@AutoConfigureMockMvc
class TeamLogoUploadTests {
    private static final byte[] PNG = realPng();
    private static final RequestPostProcessor ADMIN = user("admin").roles("ADMIN");

    @TempDir
    static Path uploadDir;

    @DynamicPropertySource
    static void uploadDir(DynamicPropertyRegistry registry) {
        registry.add("app.upload.dir", uploadDir::toString);
    }

    @Autowired
    private MockMvc mvc;

    @Autowired
    private TeamRepository teamRepository;

    @Autowired
    private StoredFileRepository storedFileRepository;

    @Autowired
    private TransactionTemplate tx;

    @AfterEach
    void cleanUp() throws IOException {
        tx.executeWithoutResult(s -> teamRepository.findAll().forEach(t -> t.changeLogo(null)));
        storedFileRepository.deleteAll();
        try (Stream<Path> files = Files.list(uploadDir)) {
            for (Path f : files.toList()) Files.delete(f);
        }
    }

    @Test
    void adminUploadSavesMetadataInDbAndContentInStorage() throws Exception {
        mvc.perform(multipart("/api/teams/{id}/logo", 1).file(png("hawks.png")).with(ADMIN).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.originalName").value("hawks.png"))
                .andExpect(jsonPath("$.contentType").value("image/png"))
                .andExpect(jsonPath("$.size").value(PNG.length));

        StoredFile meta = logoOf(1L);
        assertThat(meta.getStoredName()).endsWith(".png").isNotEqualTo("hawks.png");
        assertThat(Files.readAllBytes(uploadDir.resolve(meta.getStoredName()))).isEqualTo(PNG);
    }

    @Test
    void reuploadReplacesOldFileAndMetadata() throws Exception {
        mvc.perform(multipart("/api/teams/{id}/logo", 1).file(png("old.png")).with(ADMIN).with(csrf()))
                .andExpect(status().isOk());
        String oldName = logoOf(1L).getStoredName();

        mvc.perform(multipart("/api/teams/{id}/logo", 1).file(png("new.png")).with(ADMIN).with(csrf()))
                .andExpect(status().isOk());
        StoredFile current = logoOf(1L);

        assertThat(current.getOriginalName()).isEqualTo("new.png");
        assertThat(Files.exists(uploadDir.resolve(oldName))).isFalse();
        assertThat(storedFileRepository.count()).isEqualTo(1);
        assertThat(fileCount()).isEqualTo(1);
    }

    @Test
    void rejectsNonImagesEvenWithImageContentType() throws Exception {
        MockMultipartFile fake = new MockMultipartFile("file", "evil.png", "image/png", "<script>".getBytes());
        mvc.perform(multipart("/api/teams/{id}/logo", 1).file(fake).with(ADMIN).with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("PNG 또는 JPG 이미지만 올릴 수 있습니다."));
        // PNG 헤더 뒤에 스크립트를 붙인 가짜 이미지
        byte[] disguised = new byte[]{(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', '<', 's', 'c', 'r', 'i', 'p', 't', '>'};
        mvc.perform(multipart("/api/teams/{id}/logo", 1).file(new MockMultipartFile("file", "x.png", "image/png", disguised))
                        .with(ADMIN).with(csrf()))
                .andExpect(status().isBadRequest());
        MockMultipartFile empty = new MockMultipartFile("file", "empty.png", "image/png", new byte[0]);
        mvc.perform(multipart("/api/teams/{id}/logo", 1).file(empty).with(ADMIN).with(csrf()))
                .andExpect(status().isBadRequest());
        mvc.perform(multipart("/api/teams/{id}/logo", 1).with(ADMIN).with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("파일을 첨부해 주세요."));
        assertThat(fileCount()).isZero();
    }

    @Test
    void pathInFileNameIsNotUsedForStorage() throws Exception {
        mvc.perform(multipart("/api/teams/{id}/logo", 1).file(png("../../etc/hack.png")).with(ADMIN).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.originalName").value("hack.png"));
        assertThat(fileCount()).isEqualTo(1);
    }

    @Test
    void unknownTeamLeavesNoFile() throws Exception {
        mvc.perform(multipart("/api/teams/{id}/logo", 9999).file(png("x.png")).with(ADMIN).with(csrf()))
                .andExpect(status().isNotFound());
        assertThat(fileCount()).isZero();
    }

    @Test
    void onlyAdminCanUpload() throws Exception {
        mvc.perform(multipart("/api/teams/{id}/logo", 1).file(png("x.png")).with(csrf()))
                .andExpect(status().isUnauthorized());
        mvc.perform(multipart("/api/teams/{id}/logo", 1).file(png("x.png")).with(user("u").roles("USER")).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(multipart("/api/teams/{id}/logo", 1).file(png("x.png")).with(ADMIN))
                .andExpect(status().isForbidden());
        assertThat(fileCount()).isZero();
    }

    private static byte[] realPng() {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(new BufferedImage(4, 4, BufferedImage.TYPE_INT_ARGB), "png", out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static MockMultipartFile png(String name) {
        return new MockMultipartFile("file", name, "image/png", PNG);
    }

    private StoredFile logoOf(Long teamId) {
        return tx.execute(s -> {
            Team team = teamRepository.findById(teamId).orElseThrow();
            StoredFile file = team.getLogoFile();
            return storedFileRepository.findById(file.getId()).orElseThrow();
        });
    }

    private long fileCount() throws IOException {
        try (Stream<Path> files = Files.list(uploadDir)) {
            return files.count();
        }
    }
}
