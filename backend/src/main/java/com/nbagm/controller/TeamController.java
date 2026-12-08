package com.nbagm.controller;

import com.nbagm.dto.PlayerResponse;
import com.nbagm.dto.StoredFileResponse;
import com.nbagm.dto.TeamResponse;
import com.nbagm.service.PlayerService;
import com.nbagm.service.TeamLogoService;
import com.nbagm.service.TeamService;
import java.util.List;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/teams")
public class TeamController {
    private final TeamService teamService;
    private final PlayerService playerService;
    private final TeamLogoService teamLogoService;

    public TeamController(TeamService teamService, PlayerService playerService, TeamLogoService teamLogoService) {
        this.teamService = teamService;
        this.playerService = playerService;
        this.teamLogoService = teamLogoService;
    }

    @GetMapping
    public List<TeamResponse> findAll() {
        return teamService.findAll();
    }

    @GetMapping("/{id}/players")
    public List<PlayerResponse> findPlayers(@PathVariable Long id) {
        return playerService.findByTeam(id);
    }

    @PostMapping(value = "/{id}/logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public StoredFileResponse uploadLogo(@PathVariable Long id, @RequestParam("file") MultipartFile file) {
        return teamLogoService.upload(id, file);
    }

    // 기본은 화면에 바로 표시(inline), download=true면 원래 파일 이름으로 저장(attachment)
    @GetMapping("/{id}/logo")
    public ResponseEntity<Resource> downloadLogo(@PathVariable Long id,
                                                 @RequestParam(defaultValue = "false") boolean download,
                                                 WebRequest request) {
        TeamLogoService.LogoFile logo = teamLogoService.load(id);
        String etag = "\"" + logo.storedName() + "\"";
        if (request.checkNotModified(etag)) {
            return ResponseEntity.status(HttpStatus.NOT_MODIFIED)
                    .cacheControl(CacheControl.noCache())
                    .eTag(etag)
                    .build();
        }
        ContentDisposition.Builder builder = download ? ContentDisposition.attachment() : ContentDisposition.inline();
        String name = logo.originalName();
        // 한글 등 ASCII가 아닌 이름만 filename*=UTF-8''... 형식으로 인코딩한다
        ContentDisposition disposition = (StandardCharsets.US_ASCII.newEncoder().canEncode(name)
                ? builder.filename(name)
                : builder.filename(name, StandardCharsets.UTF_8)).build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(logo.contentType()))
                .contentLength(logo.size())
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .cacheControl(CacheControl.noCache())
                .eTag(etag)
                .body(new FileSystemResource(logo.path()));
    }

    @DeleteMapping("/{id}/logo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteLogo(@PathVariable Long id) {
        teamLogoService.delete(id);
    }
}
