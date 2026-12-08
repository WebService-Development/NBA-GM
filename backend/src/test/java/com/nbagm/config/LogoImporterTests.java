package com.nbagm.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.nbagm.entity.StoredFile;
import com.nbagm.entity.Team;
import com.nbagm.repository.StoredFileRepository;
import com.nbagm.repository.TeamRepository;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.stream.Collectors;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@DirtiesContext
class LogoImporterTests {
    private static final Path IMPORT_DIR;
    private static final Path UPLOAD_DIR;

    static {
        try {
            IMPORT_DIR = Files.createTempDirectory("logo-import");
            UPLOAD_DIR = Files.createTempDirectory("logo-upload");
            Files.write(IMPORT_DIR.resolve("ATL.png"), png());
            Files.write(IMPORT_DIR.resolve("BOS.jpg"), jpg());
            Files.writeString(IMPORT_DIR.resolve("CHI.png"), "not an image");
            Files.writeString(IMPORT_DIR.resolve("DAL.png"), "broken");
            Files.write(IMPORT_DIR.resolve("DAL.jpg"), jpg());
            Files.write(IMPORT_DIR.resolve("XYZ.png"), png());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @DynamicPropertySource
    static void dirs(DynamicPropertyRegistry registry) {
        registry.add("app.logo.import-dir", IMPORT_DIR::toString);
        registry.add("app.upload.dir", UPLOAD_DIR::toString);
    }

    @Autowired
    private LogoImporter importer;

    @Autowired
    private TeamRepository teamRepository;

    @Autowired
    private StoredFileRepository storedFileRepository;

    @Autowired
    private TransactionTemplate tx;

    @Autowired
    private com.nbagm.service.TeamLogoService teamLogoService;

    @AfterEach
    void cleanUp() throws IOException {
        tx.executeWithoutResult(s -> teamRepository.findAll().forEach(t -> t.changeLogo(null)));
        storedFileRepository.deleteAll();
        try (var files = Files.list(UPLOAD_DIR)) {
            for (Path f : files.toList()) Files.delete(f);
        }
    }

    @Test
    void importsOnceOnFirstStartAndRespectsDeletedLogos() throws IOException {
        cleanUp();
        importer.importLogos();
        // 깨진 CHI.png는 건너뛰고, 깨진 DAL.png 대신 DAL.jpg를 쓴다. 없는 팀(XYZ)은 무시한다.
        Map<String, StoredFile> logos = logos();
        assertThat(logos).containsOnlyKeys("ATL", "BOS", "DAL");
        assertThat(logos.get("ATL").getContentType()).isEqualTo("image/png");
        assertThat(logos.get("DAL").getOriginalName()).isEqualTo("DAL.jpg");
        assertThat(Files.exists(UPLOAD_DIR.resolve(logos.get("ATL").getStoredName()))).isTrue();

        // 로고가 하나라도 있으면 다시 실행해도 아무것도 하지 않는다 (지운 로고가 되살아나지 않음)
        Long atl = teamRepository.findAll().stream().filter(t -> t.getAbbreviation().equals("ATL")).findFirst().orElseThrow().getId();
        teamLogoService.delete(atl);
        importer.importLogos();
        assertThat(logos()).containsOnlyKeys("BOS", "DAL");
    }

    @Test
    void runsOnStartupWithoutDuplicates() throws IOException {
        importer.importLogos();
        importer.importLogos();
        assertThat(logos()).containsOnlyKeys("ATL", "BOS", "DAL");
        try (var files = Files.list(UPLOAD_DIR)) {
            assertThat(files.count()).isEqualTo(3);
        }
    }

    private Map<String, StoredFile> logos() {
        return tx.execute(s -> teamRepository.findAll().stream()
                .filter(t -> t.getLogoFile() != null)
                .collect(Collectors.toMap(Team::getAbbreviation,
                        t -> storedFileRepository.findById(t.getLogoFile().getId()).orElseThrow())));
    }

    private static byte[] png() throws IOException {
        return encode("png");
    }

    private static byte[] jpg() throws IOException {
        return encode("jpg");
    }

    private static byte[] encode(String format) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB), format, out);
        return out.toByteArray();
    }
}
