package com.dodibo.learncore.elearningcore.goal;

import com.dodibo.learncore.elearningcore.goal.dto.GoalRequest;
import com.dodibo.learncore.elearningcore.goal.dto.GoalResponse;
import com.dodibo.learncore.elearningcore.goal.dto.OfficialScoreRequest;

public interface StudentGoalService {

    GoalResponse getGoal();

    GoalResponse saveGoal(GoalRequest request);

    /** One score per exam date: sending it again corrects it. */
    void saveOfficialScore(OfficialScoreRequest request);
}
