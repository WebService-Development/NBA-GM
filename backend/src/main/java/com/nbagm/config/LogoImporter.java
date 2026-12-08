package com.nbagm.config;

import com.nbagm.entity.Team;
import com.nbagm.repository.StoredFileRepository;
import com.nbagm.repository.TeamRepository;
import com.nbagm.service.TeamLogoService;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

// 시드 데이터처럼 처음 한 번만: 등록된 로고가 하나도 없을 때 폴더의 ATL.png 같은 파일을 팀 로고로 등록한다.
// 그래서 관리자가 지운 로고는 재시작해도 다시 생기지 않는다.
@Component
public class LogoImporter {
    private static final Logger log = LoggerFactory.getLogger(LogoImporter.class);
    private static final List<String> EXTENSIONS = List.of(".png", ".jpg", ".jpeg");

    private final TeamRepository teamRepository;
    private final StoredFileRepository storedFileRepository;
    private final TeamLogoService teamLogoService;
    private final String importDir;

    public LogoImporter(TeamRepository teamRepository, StoredFileRepository storedFileRepository,
                        TeamLogoService teamLogoService, @Value("${app.logo.import-dir:}") String importDir) {
        this.teamRepository = teamRepository;
        this.storedFileRepository = storedFileRepository;
        this.teamLogoService = teamLogoService;
        this.importDir = importDir;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void importLogos() {
        Path dir = resolveDir();
        if (dir == null || storedFileRepository.count() > 0) {
            return;
        }
        int imported = 0;
        for (Team team : teamRepository.findAll()) {
            if (importFor(team, dir)) {
                imported++;
            }
        }
        log.info("팀 로고 {}개를 등록했습니다. ({})", imported, dir);
    }

    // 확장자별 후보를 차례로 시도해서, 깨진 파일이 있어도 다음 후보를 쓴다
    private boolean importFor(Team team, Path dir) {
        for (String extension : EXTENSIONS) {
            Path file = dir.resolve(team.getAbbreviation() + extension);
            if (!Files.isRegularFile(file)) {
                continue;
            }
            try {
                return teamLogoService.registerIfAbsent(team.getId(), file.getFileName().toString(), Files.readAllBytes(file));
            } catch (IOException | RuntimeException e) {
                log.warn("로고를 등록하지 못했습니다: {} ({})", file, e.getMessage());
            }
        }
        return false;
    }

    private Path resolveDir() {
        if (!StringUtils.hasText(importDir)) {
            return null;
        }
        try {
            Path dir = Path.of(importDir).toAbsolutePath().normalize();
            return Files.isDirectory(dir) ? dir : null;
        } catch (InvalidPathException e) {
            log.warn("로고 폴더 경로가 올바르지 않습니다: {}", importDir);
            return null;
        }
    }
}
