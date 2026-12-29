package com.dodibo.learncore.elearningcore.mini_game;

import com.dodibo.learncore.elearningcore.mini_game.dto.AdminMiniGameResponse;
import com.dodibo.learncore.elearningcore.mini_game.dto.CreateMiniGameRequest;
import com.dodibo.learncore.elearningcore.mini_game.dto.UpdateMiniGameRequest;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static com.dodibo.learncore.permission.PermissionCodes.TENANT_MINI_GAME_CREATE;
import static com.dodibo.learncore.permission.PermissionCodes.TENANT_MINI_GAME_DELETE;
import static com.dodibo.learncore.permission.PermissionCodes.TENANT_MINI_GAME_READ;
import static com.dodibo.learncore.permission.PermissionCodes.TENANT_MINI_GAME_UPDATE;

/** For the staff. Students use {@link MiniGameController}. */
@RestController
@RequestMapping("admin/mini-games")
@RequiredArgsConstructor
@Tag(name = "Mini Games Management")
public class AdminMiniGameController {

    private final AdminMiniGameService adminMiniGameService;

    @GetMapping
    @PreAuthorize("@authz.can('" + TENANT_MINI_GAME_READ + "')")
    public ResponseEntity<List<AdminMiniGameResponse>> listMiniGames() {
        return ResponseEntity.ok(adminMiniGameService.getGames());
    }

    @GetMapping("{uuid}")
    @PreAuthorize("@authz.can('" + TENANT_MINI_GAME_READ + "')")
    public ResponseEntity<AdminMiniGameResponse> getMiniGame(@PathVariable String uuid) {
        return ResponseEntity.ok(adminMiniGameService.getGame(uuid));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@authz.can('" + TENANT_MINI_GAME_CREATE + "')")
    public ResponseEntity<AdminMiniGameResponse> createMiniGame(@RequestBody @Valid CreateMiniGameRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminMiniGameService.createGame(request));
    }

    @PatchMapping("{uuid}")
    @PreAuthorize("@authz.can('" + TENANT_MINI_GAME_UPDATE + "')")
    public ResponseEntity<AdminMiniGameResponse> updateMiniGame(
            @PathVariable String uuid, @RequestBody @Valid UpdateMiniGameRequest request) {
        return ResponseEntity.ok(adminMiniGameService.updateGame(uuid, request));
    }

    @DeleteMapping("{uuid}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("@authz.can('" + TENANT_MINI_GAME_DELETE + "')")
    public ResponseEntity<Void> deleteMiniGame(@PathVariable String uuid) {
        adminMiniGameService.deleteGame(uuid);
        return ResponseEntity.noContent().build();
    }
}
