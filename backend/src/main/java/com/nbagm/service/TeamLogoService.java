package com.nbagm.service;

import com.nbagm.dto.StoredFileResponse;
import com.nbagm.entity.StoredFile;
import com.nbagm.entity.Team;
import com.nbagm.exception.NotFoundException;
import com.nbagm.repository.StoredFileRepository;
import com.nbagm.repository.TeamRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

@Service
public class TeamLogoService {
    private static final Logger log = LoggerFactory.getLogger(TeamLogoService.class);
    private final TeamRepository teamRepository;
    private final StoredFileRepository storedFileRepository;
    private final FileStorageService fileStorage;

    public TeamLogoService(TeamRepository teamRepository, StoredFileRepository storedFileRepository,
                           FileStorageService fileStorage) {
        this.teamRepository = teamRepository;
        this.storedFileRepository = storedFileRepository;
        this.fileStorage = fileStorage;
    }

    @Transactional
    public StoredFileResponse upload(Long teamId, MultipartFile file) {
        Team team = lockTeam(teamId);
        return replaceLogo(team, fileStorage.storeImage(file));
    }

    @Transactional
    public boolean registerIfAbsent(Long teamId, String originalFilename, byte[] bytes) {
        Team team = lockTeam(teamId);
        if (team.getLogoFile() != null || team.isLogoImportDisabled()) {
            return false;
        }
        replaceLogo(team, fileStorage.storeImage(originalFilename, bytes));
        return true;
    }

    @Transactional
    public void delete(Long teamId) {
        Team team = lockTeam(teamId);
        StoredFile logo = team.getLogoFile();
        if (logo == null) {
            throw new NotFoundException("등록된 로고가 없습니다.");
        }
        team.removeLogo();
        storedFileRepository.delete(logo);
        String name = logo.getStoredName();
        afterCommit(() -> fileStorage.delete(name), () -> {});
    }

    private Team lockTeam(Long teamId) {
        return teamRepository.lockById(teamId)
                .orElseThrow(() -> new NotFoundException("구단을 찾을 수 없습니다. id=" + teamId));
    }

    private StoredFileResponse replaceLogo(Team team, StoredFile stored) {
        StoredFile previous = team.getLogoFile();
        String oldName = previous == null ? null : previous.getStoredName();
        afterCommit(() -> { if (oldName != null) fileStorage.delete(oldName); },
                () -> fileStorage.delete(stored.getStoredName()));

        StoredFile saved = storedFileRepository.save(stored);
        team.changeLogo(saved);
        if (previous != null) {
            storedFileRepository.delete(previous);
        }
        return StoredFileResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public LogoFile load(Long teamId) {
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new NotFoundException("구단을 찾을 수 없습니다. id=" + teamId));
        StoredFile logo = team.getLogoFile();
        if (logo == null) {
            throw new NotFoundException("등록된 로고가 없습니다.");
        }
        Path path = fileStorage.pathOf(logo.getStoredName());
        if (!Files.isReadable(path)) {
            throw new NotFoundException("로고 파일을 찾을 수 없습니다.");
        }
        return new LogoFile(path, logo.getStoredName(), logo.getOriginalName(), logo.getContentType(), logo.getSize());
    }

    private static void afterCommit(Runnable onCommit, Runnable onRollback) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                try {
                    (status == STATUS_COMMITTED ? onCommit : onRollback).run();
                } catch (RuntimeException e) {
                    log.warn("저장소 파일을 정리하지 못했습니다: {}", e.getMessage());
                }
            }
        });
    }

    public record LogoFile(Path path, String storedName, String originalName, String contentType, long size) {}
}
