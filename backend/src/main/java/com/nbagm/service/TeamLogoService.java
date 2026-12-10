package com.nbagm.service;

import com.nbagm.dto.StoredFileResponse;
import com.nbagm.entity.StoredFile;
import com.nbagm.entity.Team;
import com.nbagm.exception.NotFoundException;
import com.nbagm.repository.StoredFileRepository;
import com.nbagm.repository.TeamRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class TeamLogoService {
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
        fileStorage.deleteAfterCommit(logo.getStoredName());
    }

    private Team lockTeam(Long teamId) {
        return teamRepository.lockById(teamId)
                .orElseThrow(() -> new NotFoundException("구단을 찾을 수 없습니다. id=" + teamId));
    }

    private StoredFileResponse replaceLogo(Team team, StoredFile stored) {
        fileStorage.deleteOnRollback(stored.getStoredName());
        StoredFile previous = team.getLogoFile();
        StoredFile saved = storedFileRepository.save(stored);
        team.changeLogo(saved);
        if (previous != null) {
            storedFileRepository.delete(previous);
            fileStorage.deleteAfterCommit(previous.getStoredName());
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
        return fileStorage.open(logo);
    }
}
