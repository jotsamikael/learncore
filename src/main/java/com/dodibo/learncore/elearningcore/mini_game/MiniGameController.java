package com.dodibo.learncore.elearningcore.mini_game;

import com.dodibo.learncore.elearningcore.mini_game.dto.MiniGameResponse;
import com.dodibo.learncore.elearningcore.mini_game.dto.MiniGameResultResponse;
import com.dodibo.learncore.elearningcore.mini_game.dto.MiniGameStatsResponse;
import com.dodibo.learncore.elearningcore.mini_game.dto.SaveMiniGameResultRequest;
import com.dodibo.learncore.elearningcore.session.dto.QuizQuestionResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static com.dodibo.learncore.permission.PermissionCodes.TENANT_SESSION_CREATE;
import static com.dodibo.learncore.permission.PermissionCodes.TENANT_SESSION_READ;

@RestController
@RequiredArgsConstructor
@Tag(name = "Mini Games")
public class MiniGameController {

    private final MiniGameService miniGameService;

    @GetMapping("mini-games")
    @PreAuthorize("@authz.can('" + TENANT_SESSION_READ + "')")
    public ResponseEntity<List<MiniGameResponse>> getGames() {
        return ResponseEntity.ok(miniGameService.getGames());
    }

    @GetMapping("mini-games/{uuid}/questions")
    @PreAuthorize("@authz.can('" + TENANT_SESSION_READ + "')")
    public ResponseEntity<List<QuizQuestionResponse>> drawQuestions(@PathVariable String uuid) {
        return ResponseEntity.ok(miniGameService.drawQuestions(uuid));
    }

    @PostMapping("mini-games/{uuid}/results")
    @PreAuthorize("@authz.can('" + TENANT_SESSION_CREATE + "')")
    public ResponseEntity<MiniGameResultResponse> saveResult(
            @PathVariable String uuid, @RequestBody @Valid SaveMiniGameResultRequest request) {
        return ResponseEntity.ok(miniGameService.saveResult(uuid, request));
    }

    @GetMapping("stats/mini-games")
    @PreAuthorize("@authz.can('" + TENANT_SESSION_READ + "')")
    public ResponseEntity<MiniGameStatsResponse> getStats() {
        return ResponseEntity.ok(miniGameService.getStats());
    }
}
