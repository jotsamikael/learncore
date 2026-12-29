package com.dodibo.learncore.elearningcore.leaderboard;

import com.dodibo.learncore.elearningcore.leaderboard.dto.StudentLeaderboardResponse;
import com.dodibo.learncore.elearningcore.leaderboard.enums.LeaderboardPeriod;

public interface StudentLeaderboardService {

    StudentLeaderboardResponse getLeaderboard(LeaderboardPeriod period);
}
