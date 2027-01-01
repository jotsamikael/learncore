package com.dodibo.learncore.elearningcore.session;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.List;
import java.util.ArrayList;
import com.dodibo.learncore.elearningcore.session.enums.SessionStatus;
import com.dodibo.learncore.elearningcore.session.enums.SessionType;
import com.dodibo.learncore.elearningcore.session.dto.SubmittedQuizResponse;
import com.dodibo.learncore.elearningcore.session.dto.QuizResultResponse;
import com.dodibo.learncore.elearningcore.session.dto.QuizReviewResponse;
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

    public QuizResultResponse toResultResponse(
            QuizSession session,
            Long rank,
            Long participants,
            LocalDateTime reviewAvailableAt,
            List<QuizResultResponse.CategoryResult> byCategory
    ) {
        boolean graded = session.getStatus() == SessionStatus.GRADED;
        return new QuizResultResponse(
                session.getUuid(),
                session.getSessionType(),
                session.getStatus(),
                session.getCompletedAt(),
                session.getTotalQuestions(),
                graded ? session.getCorrectAnswers() : null,
                session.getScorePercentage(),
                session.getDurationSeconds(),
                session.getXpEarned(),
                rank,
                participants,
                reviewAvailableAt,
                byCategory
        );
    }

    /**
     * @param options   question id to its options, deleted ones included
     * @param bookmarks question id to bookmark uuid
     */
    public QuizReviewResponse toReviewResponse(
            QuizSession session,
            List<QuizSessionAnswer> answers,
            Map<Long, List<QuestionOption>> options,
            Map<Long, String> bookmarks
    ) {
        List<QuizReviewResponse.Item> items = new ArrayList<>();
        for (QuizSessionAnswer answer : answers) {
            Question question = answer.getQuestion();
            // A deleted option is shown only to the student who chose it
            List<QuestionOption> shown = options.getOrDefault(question.getId(), List.of()).stream()
                    .filter(option -> !option.isDeleted() || answer.getSelectedOptions().contains(option))
                    .toList();
            WrittenAnswerConfig written = question.getWrittenAnswerConfig();
            items.add(new QuizReviewResponse.Item(
                    toQuizQuestion(question, answer.getPosition(), shown, bookmarks.get(question.getId()), true),
                    toMyAnswer(answer, shown),
                    written == null ? null : written.getReferenceAnswer()));
        }
        return new QuizReviewResponse(session.getUuid(), session.getSessionType(), session.getStatus(), items);
    }

    private static QuizReviewResponse.MyAnswer toMyAnswer(QuizSessionAnswer answer, List<QuestionOption> options) {
        return new QuizReviewResponse.MyAnswer(
                answer.isAnswered(),
                options.stream().filter(answer.getSelectedOptions()::contains).map(QuestionOption::getUuid).toList(),
                answer.getAnswerText(),
                answer.getTimeSpentSeconds(),
                answer.getCorrect(),
                answer.getScore(),
                answer.getMaxScore(),
                answer.getGradingFeedback(),
                answer.isExcluded()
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
        return new StartedQuizResponse(
                session.getUuid(),
                session.getSessionType(),
                session.getStatus(),
                session.getStartedAt(),
                exam ? session.getWeeklyQuiz().getDurationMinutes() * 60 : null,
                toQuizQuestions(questions, options, bookmarks, session.getSessionType().sendsAnswers())
        );
    }

    /**
     * @param options   question id to its options
     * @param bookmarks question id to bookmark uuid
     */
    public List<QuizQuestionResponse> toQuizQuestions(
            List<Question> questions,
            Map<Long, List<QuestionOption>> options,
            Map<Long, String> bookmarks,
            boolean withCorrection
    ) {
        List<QuizQuestionResponse> items = new ArrayList<>();
        for (Question question : questions) {
            items.add(toQuizQuestion(
                    question,
                    items.size() + 1,
                    options.getOrDefault(question.getId(), List.of()),
                    bookmarks.get(question.getId()),
                    withCorrection));
        }
        return items;
    }

    private QuizQuestionResponse toQuizQuestion(
            Question question,
            int position,
            List<QuestionOption> options,
            String bookmarkUuid,
            boolean withCorrection
    ) {
        List<String> correctUuids = options.stream()
                .filter(option -> option.isCorrect() && !option.isDeleted())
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
