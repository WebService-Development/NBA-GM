package com.nbagm.service;

import com.nbagm.dto.StoredFileResponse;
import com.nbagm.entity.StoredFile;
import com.nbagm.entity.Team;
import com.nbagm.exception.NotFoundException;
import com.nbagm.repository.StoredFileRepository;
import com.nbagm.repository.TeamRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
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
        // 같은 팀에 동시에 올리면 한쪽 로고가 연결 없이 남을 수 있어 팀 행을 잠근다
        Team team = teamRepository.lockById(teamId)
                .orElseThrow(() -> new NotFoundException("구단을 찾을 수 없습니다. id=" + teamId));

        StoredFile stored = fileStorage.storeImage(file);
        StoredFile previous = team.getLogoFile();
        String oldName = previous == null ? null : previous.getStoredName();
        // 파일을 저장한 직후 등록해서, 이후 어느 단계에서 실패해도 새 파일이 남지 않게 한다
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_COMMITTED) {
                    if (oldName != null) fileStorage.delete(oldName);
                } else {
                    fileStorage.delete(stored.getStoredName());
                }
            }
        });

        StoredFile saved = storedFileRepository.save(stored);
        team.changeLogo(saved);
        if (previous != null) {
            storedFileRepository.delete(previous);
        }
        return StoredFileResponse.from(saved);
    }
}
