package com.nbagm.league.service;

import com.nbagm.entity.StoredFile;
import com.nbagm.league.entity.SaveGame;
import com.nbagm.league.repository.SaveGameRepository;
import com.nbagm.repository.StoredFileRepository;
import com.nbagm.service.FileStorageService;
import com.nbagm.service.LogoFile;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SaveLogoService {
    private final SaveGameRepository saves;
    private final StoredFileRepository files;
    private final FileStorageService storage;

    public SaveLogoService(SaveGameRepository saves, StoredFileRepository files, FileStorageService storage) {
        this.saves = saves;
        this.files = files;
        this.storage = storage;
    }

    @Transactional
    public SaveGame upload(String key, UUID saveId, MultipartFile file) {
        SaveGame save = saves.findOwnedForUpdate(saveId, LeagueGameService.ownerHash(key)).orElseThrow(this::saveNotFound);
        StoredFile stored = storage.storeImage(file);
        storage.deleteOnRollback(stored.getStoredName());
        StoredFile previous = save.logoFile();
        save.changeLogo(files.save(stored));
        if (previous != null) remove(previous);
        return save;
    }

    @Transactional
    public SaveGame delete(String key, UUID saveId) {
        SaveGame save = saves.findOwnedForUpdate(saveId, LeagueGameService.ownerHash(key)).orElseThrow(this::saveNotFound);
        StoredFile logo = save.logoFile();
        if (logo == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "등록한 구단 로고가 없습니다.");
        save.changeLogo(null);
        remove(logo);
        return save;
    }

    @Transactional(readOnly = true)
    public LogoFile load(String key, UUID saveId) {
        SaveGame save = saves.findByIdAndOwnerHash(saveId, LeagueGameService.ownerHash(key)).orElseThrow(this::saveNotFound);
        if (save.logoFile() == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "등록한 구단 로고가 없습니다.");
        return storage.open(save.logoFile());
    }

    private void remove(StoredFile file) {
        files.delete(file);
        storage.deleteAfterCommit(file.getStoredName());
    }

    private ResponseStatusException saveNotFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "저장을 찾을 수 없습니다.");
    }
}
