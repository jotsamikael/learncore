package com.dodibo.learncore.elearningcore.session;

import java.util.Map;
import java.util.List;
import java.util.ArrayList;
import com.dodibo.learncore.elearningcore.session.enums.SessionStatus;
import com.dodibo.learncore.elearningcore.session.enums.SessionType;
import com.dodibo.learncore.elearningcore.session.dto.SubmittedQuizResponse;
import com.dodibo.learncore.elearningcore.session.dto.StartedQuizResponse;
import com.dodibo.learncore.elearningcore.session.dto.QuizQuestionResponse;
import com.dodibo.learncore.elearningcore.question_option.QuestionOption;
import com.dodibo.learncore.elearningcore.question.WrittenAnswerConfig;
import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.elearningcore.category.Category;
import com.dodibo.learncore.elearningcore.daily_quiz.DailyQuiz;
import com.dodibo.learncore.elearningcore.session.dto.QuizSessionResponse;
import com.dodibo.learncore.elearningcore.weekly_quiz.WeeklyQuiz;
import org.springframework.stereotype.Component;


@Component
public class QuizSessionMapper {

    public QuizSessionResponse toResponse(QuizSession session) {
        if (session == null) {
            return null;
        }
        Category category = session.getCategory();
        DailyQuiz dailyQuiz = session.getDailyQuiz();
        WeeklyQuiz weeklyQuiz = session.getWeeklyQuiz();
        return new QuizSessionResponse(
                session.getUuid(),
                session.getSessionType(),
                category != null ? category.getUuid() : null,
                dailyQuiz != null ? dailyQuiz.getUuid() : null,
                weeklyQuiz != null ? weeklyQuiz.getUuid() : null,
                session.getStartedAt(),
                session.getCompletedAt(),
                session.getTotalQuestions(),
                session.getCorrectAnswers(),
                session.getScorePercentage(),
                session.getXpEarned(),
                session.getDurationSeconds()
        );
    }

    public SubmittedQuizResponse toSubmittedResponse(QuizSession session) {
        boolean graded = session.getStatus() == SessionStatus.GRADED;
        return new SubmittedQuizResponse(
                session.getUuid(),
                session.getStatus(),
                session.getTotalQuestions(),
                graded ? session.getCorrectAnswers() : null,
                session.getScorePercentage(),
                session.getDurationSeconds(),
                session.getXpEarned()
        );
    }

    /** @param bookmarks question id to bookmark uuid */
    public StartedQuizResponse toStartedResponse(
            QuizSession session,
            List<Question> questions,
            Map<Long, List<QuestionOption>> options,
            Map<Long, String> bookmarks
    ) {
        boolean exam = session.getSessionType() == SessionType.WEEKLY;
        List<QuizQuestionResponse> items = new ArrayList<>();
        for (Question question : questions) {
            items.add(toQuizQuestion(
                    question,
                    items.size() + 1,
                    options.getOrDefault(question.getId(), List.of()),
                    bookmarks.get(question.getId()),
                    !exam));
        }
        return new StartedQuizResponse(
                session.getUuid(),
                session.getSessionType(),
                session.getStatus(),
                session.getStartedAt(),
                exam ? session.getWeeklyQuiz().getDurationMinutes() * 60 : null,
                items
        );
    }

    private QuizQuestionResponse toQuizQuestion(
            Question question,
            int position,
            List<QuestionOption> options,
            String bookmarkUuid,
            boolean withCorrection
    ) {
        List<String> correctUuids = options.stream()
                .filter(QuestionOption::isCorrect)
                .map(QuestionOption::getUuid)
                .toList();
        WrittenAnswerConfig written = question.getWrittenAnswerConfig();
        return new QuizQuestionResponse(
                question.getUuid(),
                position,
                question.getQuestionType(),
                question.getDifficultyLevel(),
                question.getQuestionText(),
                question.getImageUrl(),
                question.getCategory().getUuid(),
                question.getCategory().getName(),
                correctUuids.size() > 1,
                written == null ? null : written.getAnswerFormat(),
                bookmarkUuid,
                options.stream()
                        .map(o -> new QuizQuestionResponse.Option(o.getUuid(), o.getOptionText(), o.getImageUrl()))
                        .toList(),
                withCorrection ? new QuizQuestionResponse.Correction(correctUuids, question.getExplanation()) : null
        );
    }
}
