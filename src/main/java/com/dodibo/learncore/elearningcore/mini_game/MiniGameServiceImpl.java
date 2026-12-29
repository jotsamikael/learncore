package com.dodibo.learncore.elearningcore.mini_game;

import com.dodibo.learncore.common.tenant.TenantMemberResolver;
import com.dodibo.learncore.elearningcore.mini_game.dto.MiniGameResponse;
import com.dodibo.learncore.elearningcore.mini_game.dto.MiniGameResultResponse;
import com.dodibo.learncore.elearningcore.mini_game.dto.MiniGameStatsResponse;
import com.dodibo.learncore.elearningcore.mini_game.dto.MiniGameStatsResponse.GameStats;
import com.dodibo.learncore.elearningcore.mini_game.dto.MiniGameTotals;
import com.dodibo.learncore.elearningcore.mini_game.dto.SaveMiniGameResultRequest;
import com.dodibo.learncore.elearningcore.mini_game.enums.MiniGameType;
import com.dodibo.learncore.elearningcore.session.QuizQuestionLoader;
import com.dodibo.learncore.elearningcore.session.QuizQuestionPicker;
import com.dodibo.learncore.elearningcore.session.dto.QuizQuestionResponse;
import com.dodibo.learncore.exception.OperationNotPermittedException;
import com.dodibo.learncore.exception.ResourceNotFoundException;
import com.dodibo.learncore.student.Student;
import com.dodibo.learncore.student.StudentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** The scores come from the phone and could be faked, so mini-games earn no XP. */
@Service
@RequiredArgsConstructor
public class MiniGameServiceImpl implements MiniGameService {

    /** More than a student can answer before the time runs out, so that the phone needs a single call. */
    private static final int SPEED_QUIZ_QUESTIONS = 50;

    private final MiniGameRepository miniGameRepository;
    private final MiniGameResultRepository miniGameResultRepository;
    private final MiniGameMapper miniGameMapper;
    private final StudentRepository studentRepository;
    private final QuizQuestionPicker quizQuestionPicker;
    private final QuizQuestionLoader quizQuestionLoader;
    private final TenantMemberResolver tenantMemberResolver;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public List<MiniGameResponse> getGames() {
        Student student = requireStudent();
        return findGames(student).stream()
                .filter(game -> canBePlayed(game, student))
                .map(miniGameMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<QuizQuestionResponse> drawQuestions(String gameUuid) {
        Student student = requireStudent();
        MiniGame game = requireGame(gameUuid, student);
        if (game.getType() != MiniGameType.SPEED_QUIZ) {
            throw new OperationNotPermittedException("Only a SPEED_QUIZ has questions");
        }
        List<Long> questionIds =
                quizQuestionPicker.drawRandomQuestions(student, game.getCategory(), SPEED_QUIZ_QUESTIONS);
        if (questionIds.isEmpty()) {
            throw new ResourceNotFoundException("No question is available for this game");
        }
        return quizQuestionLoader.loadWithCorrections(student.getId(), questionIds);
    }

    @Override
    @Transactional
    public MiniGameResultResponse saveResult(String gameUuid, SaveMiniGameResultRequest request) {
        requirePossible(request);
        // First query on purpose: a second sending waits here, then finds the result already saved
        Student student = studentRepository.findByIdForUpdate(tenantMemberResolver.requireCurrentUser().getId())
                .orElseThrow(() -> new OperationNotPermittedException("Only students can play mini-games"));
        MiniGame game = requireGame(gameUuid, student);

        MiniGameResult result = miniGameResultRepository
                .findByStudent_IdAndClientResultId(student.getId(), request.clientResultId())
                .orElseGet(() -> miniGameResultRepository.save(toResult(student, game, request)));
        if (!result.getMiniGame().getId().equals(game.getId())) {
            throw new OperationNotPermittedException("This clientResultId was already used for another game");
        }

        int bestOther = miniGameResultRepository.findBestOtherScore(student.getId(), game.getId(), result.getId());
        return new MiniGameResultResponse(
                game.getUuid(),
                result.getScore(),
                Math.max(result.getScore(), bestOther),
                result.getScore() > bestOther);
    }

    @Override
    @Transactional(readOnly = true)
    public MiniGameStatsResponse getStats() {
        Student student = requireStudent();
        Map<Long, MiniGameTotals> byGame = miniGameResultRepository.findTotalsByGame(student.getId()).stream()
                .collect(Collectors.toMap(MiniGameTotals::miniGameId, Function.identity()));

        long gamesPlayed = 0;
        long durationSeconds = 0;
        List<GameStats> games = new ArrayList<>();
        for (MiniGame game : findGames(student)) {
            MiniGameTotals totals = byGame.get(game.getId());
            if (totals != null) {
                gamesPlayed += totals.gamesPlayed();
                durationSeconds += totals.durationSeconds();
                games.add(toStats(game, totals));
            } else if (canBePlayed(game, student)) {
                games.add(new GameStats(game.getUuid(), game.getName(), game.getType(), 0, null, null));
            }
        }
        return new MiniGameStatsResponse(gamesPlayed, durationSeconds, games);
    }

    private Student requireStudent() {
        if (!(tenantMemberResolver.requireCurrentUser() instanceof Student student)) {
            throw new OperationNotPermittedException("Only students can play mini-games");
        }
        return student;
    }

    private List<MiniGame> findGames(Student student) {
        return miniGameRepository.findByTenant_IdAndIsDeletedFalseOrderByDisplayOrderAscIdAsc(student.getTenantId());
    }

    private MiniGame requireGame(String uuid, Student student) {
        return miniGameRepository.findByUuidAndTenant_IdAndIsDeletedFalse(uuid, student.getTenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Mini-game not found: " + uuid));
    }

    private boolean canBePlayed(MiniGame game, Student student) {
        return switch (game.getType()) {
            case CALCULATION -> true;
            case SPEED_QUIZ -> !quizQuestionPicker.drawRandomQuestions(student, game.getCategory(), 1).isEmpty();
        };
    }

    private static void requirePossible(SaveMiniGameResultRequest request) {
        if (request.correct() > request.total()) {
            throw new OperationNotPermittedException("correct cannot be greater than total");
        }
        if (request.correct() == 0 && request.score() > 0) {
            throw new OperationNotPermittedException("score must be 0 without a correct answer");
        }
    }

    private MiniGameResult toResult(Student student, MiniGame game, SaveMiniGameResultRequest request) {
        return MiniGameResult.builder()
                .student(student)
                .clientResultId(request.clientResultId())
                .miniGame(game)
                .score(request.score())
                .correctAnswers(request.correct())
                .totalQuestions(request.total())
                .durationSeconds(request.durationSeconds())
                .playedAt(playedAt(request.playedAt()))
                .build();
    }

    /** The phone's clock can be wrong: a game cannot end in the future. */
    private LocalDateTime playedAt(Instant playedAt) {
        Instant now = clock.instant();
        return LocalDateTime.ofInstant(playedAt == null || playedAt.isAfter(now) ? now : playedAt, clock.getZone());
    }

    private static GameStats toStats(MiniGame game, MiniGameTotals totals) {
        return new GameStats(game.getUuid(), game.getName(), game.getType(),
                totals.gamesPlayed(), totals.bestScore(), accuracy(totals));
    }

    private static BigDecimal accuracy(MiniGameTotals totals) {
        return totals.totalQuestions() == 0
                ? null
                : BigDecimal.valueOf(totals.correctAnswers() * 100)
                        .divide(BigDecimal.valueOf(totals.totalQuestions()), 2, RoundingMode.HALF_UP);
    }
}
