package com.dodibo.learncore.elearningcore.mini_game;

import com.dodibo.learncore.elearningcore.category.Category;
import com.dodibo.learncore.elearningcore.mini_game.dto.AdminMiniGameResponse;
import com.dodibo.learncore.elearningcore.mini_game.dto.MiniGameResponse;
import com.dodibo.learncore.elearningcore.mini_game.enums.MiniGameType;
import org.springframework.stereotype.Component;

@Component
public class MiniGameMapper {

    public MiniGameResponse toResponse(MiniGame game) {
        return new MiniGameResponse(game.getUuid(), game.getName(), game.getType(), game.getDurationSeconds(),
                speedQuiz(game), calculation(game));
    }

    public AdminMiniGameResponse toAdminResponse(MiniGame game) {
        return new AdminMiniGameResponse(game.getUuid(), game.getName(), game.getType(), game.getDurationSeconds(),
                game.getDisplayOrder(), speedQuiz(game), calculation(game));
    }

    private static MiniGameResponse.SpeedQuiz speedQuiz(MiniGame game) {
        if (game.getType() != MiniGameType.SPEED_QUIZ) {
            return null;
        }
        Category category = game.getCategory();
        return category == null
                ? new MiniGameResponse.SpeedQuiz(null, null)
                : new MiniGameResponse.SpeedQuiz(category.getUuid(), category.getName());
    }

    private static MiniGameResponse.Calculation calculation(MiniGame game) {
        return game.getType() == MiniGameType.CALCULATION
                ? new MiniGameResponse.Calculation(game.getOperations(), game.getMaxNumber())
                : null;
    }
}
