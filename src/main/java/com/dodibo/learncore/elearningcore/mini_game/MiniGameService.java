package com.dodibo.learncore.elearningcore.mini_game;

import com.dodibo.learncore.elearningcore.mini_game.dto.MiniGameResponse;
import com.dodibo.learncore.elearningcore.mini_game.dto.MiniGameResultResponse;
import com.dodibo.learncore.elearningcore.mini_game.dto.MiniGameStatsResponse;
import com.dodibo.learncore.elearningcore.mini_game.dto.SaveMiniGameResultRequest;
import com.dodibo.learncore.elearningcore.session.dto.QuizQuestionResponse;

import java.util.List;

public interface MiniGameService {

    /** The games of the student's tenant. A SPEED_QUIZ without any question is left out. */
    List<MiniGameResponse> getGames();

    /** New random questions at each call, for a SPEED_QUIZ. */
    List<QuizQuestionResponse> drawQuestions(String gameUuid);

    /** Safe to send again: a game already saved is not counted twice. */
    MiniGameResultResponse saveResult(String gameUuid, SaveMiniGameResultRequest request);

    MiniGameStatsResponse getStats();
}
