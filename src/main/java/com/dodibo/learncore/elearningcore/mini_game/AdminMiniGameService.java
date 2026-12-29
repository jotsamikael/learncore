package com.dodibo.learncore.elearningcore.mini_game;

import com.dodibo.learncore.elearningcore.mini_game.dto.AdminMiniGameResponse;
import com.dodibo.learncore.elearningcore.mini_game.dto.CreateMiniGameRequest;
import com.dodibo.learncore.elearningcore.mini_game.dto.UpdateMiniGameRequest;

import java.util.List;

/** Lets the staff choose the games of their tenant. */
public interface AdminMiniGameService {

    /** In display order. Includes the games students cannot see because they have no question yet. */
    List<AdminMiniGameResponse> getGames();

    AdminMiniGameResponse getGame(String uuid);

    AdminMiniGameResponse createGame(CreateMiniGameRequest request);

    AdminMiniGameResponse updateGame(String uuid, UpdateMiniGameRequest request);

    /** Withdraws the game. Its results stay in the database. */
    void deleteGame(String uuid);
}
