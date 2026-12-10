package com.nbagm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nbagm.league.repository.SaveGameRepository;
import com.nbagm.repository.StoredFileRepository;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@AutoConfigureMockMvc
class SaveLogoApiTests {
    private static final RequestPostProcessor OWNER = user("logo-owner@example.test");
    private static final RequestPostProcessor OTHER = user("logo-other@example.test");

    @TempDir
    static Path uploadDir;

    @DynamicPropertySource
    static void uploadDir(DynamicPropertyRegistry registry) {
        registry.add("app.upload.dir", uploadDir::toString);
    }

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private SaveGameRepository saves;
    @Autowired private StoredFileRepository storedFiles;
    @Autowired private TransactionTemplate tx;

    @AfterEach
    void cleanUp() throws IOException {
        tx.executeWithoutResult(s -> saves.findAll().forEach(save -> save.changeLogo(null)));
        storedFiles.deleteAll();
        try (Stream<Path> files = Files.list(uploadDir)) {
            for (Path f : files.toList()) Files.delete(f);
        }
    }

    @Test
    void ownerUploadsReplacesAndRemovesLogoForOwnSaveOnly() throws Exception {
        String path = createSave();
        mvc.perform(get(path).with(OWNER)).andExpect(jsonPath("$.save.logoUrl").doesNotExist());
        String sharedTeams = mvc.perform(get("/api/teams")).andReturn().getResponse().getContentAsString();

        byte[] first = png(4);
        JsonNode uploaded = read(mvc.perform(multipart(path + "/logo").file(file(first)).with(OWNER).with(csrf()))
                .andExpect(status().isOk()));
        String firstUrl = uploaded.path("logoUrl").asText();
        assertThat(firstUrl).startsWith(path + "/logo?v=");
        mvc.perform(get(firstUrl).with(OWNER)).andExpect(status().isOk()).andExpect(content().bytes(first));
        assertThat(fileCount()).isEqualTo(1);

        byte[] second = png(8);
        String secondUrl = read(mvc.perform(multipart(path + "/logo").file(file(second)).with(OWNER).with(csrf()))
                .andExpect(status().isOk())).path("logoUrl").asText();
        assertThat(secondUrl).isNotEqualTo(firstUrl);
        mvc.perform(get(secondUrl).with(OWNER)).andExpect(content().bytes(second));
        assertThat(fileCount()).isEqualTo(1);
        assertThat(storedFiles.count()).isEqualTo(1);

        assertThat(mvc.perform(get("/api/teams")).andReturn().getResponse().getContentAsString()).isEqualTo(sharedTeams);

        mvc.perform(delete(path + "/logo").with(OWNER).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.logoUrl").doesNotExist());
        mvc.perform(get(path + "/logo").with(OWNER)).andExpect(status().isNotFound());
        assertThat(fileCount()).isZero();
        assertThat(storedFiles.count()).isZero();
    }

    @Test
    void otherUsersAndAnonymousCannotTouchTheLogo() throws Exception {
        String path = createSave();
        mvc.perform(multipart(path + "/logo").file(file(png(4))).with(OWNER).with(csrf())).andExpect(status().isOk());

        mvc.perform(get(path + "/logo").with(OTHER)).andExpect(status().isNotFound());
        mvc.perform(multipart(path + "/logo").file(file(png(4))).with(OTHER).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(delete(path + "/logo").with(OTHER).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(get(path + "/logo")).andExpect(status().isUnauthorized());
        mvc.perform(multipart(path + "/logo").file(file(png(4))).with(OWNER)).andExpect(status().isForbidden());
        mvc.perform(get(path + "/logo").with(OWNER)).andExpect(status().isOk());
    }

    @Test
    void rejectsNonImageWithoutStoringAnything() throws Exception {
        String path = createSave();
        mvc.perform(multipart(path + "/logo").file(new MockMultipartFile("file", "logo.png", "image/png", "not an image".getBytes()))
                        .with(OWNER).with(csrf()))
                .andExpect(status().isBadRequest());
        mvc.perform(delete(path + "/logo").with(OWNER).with(csrf())).andExpect(status().isNotFound());
        assertThat(fileCount()).isZero();
        assertThat(storedFiles.count()).isZero();
    }

    private String createSave() throws Exception {
        JsonNode save = read(mvc.perform(post("/api/league/saves").with(OWNER).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"teamCode\":\"LAL\"}")).andExpect(status().isCreated()));
        return "/api/league/saves/" + save.path("id").asText();
    }

    private JsonNode read(org.springframework.test.web.servlet.ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private static MockMultipartFile file(byte[] bytes) {
        return new MockMultipartFile("file", "club.png", "image/png", bytes);
    }

    private static byte[] png(int size) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB), "png", out);
        return out.toByteArray();
    }

    private long fileCount() throws IOException {
        try (Stream<Path> files = Files.list(uploadDir)) {
            return files.count();
        }
    }
}
