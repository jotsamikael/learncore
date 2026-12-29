package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.elearningcore.bookmark.Bookmark;
import com.dodibo.learncore.elearningcore.bookmark.BookmarkRepository;
import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.elearningcore.question_option.QuestionOption;
import com.dodibo.learncore.elearningcore.question_option.QuestionOptionRepository;
import com.dodibo.learncore.elearningcore.session.dto.QuizQuestionResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Loads chosen questions with everything a student sees. Used by the quizzes and the mini-games. */
@Component
@RequiredArgsConstructor
public class QuizQuestionLoader {

    private final QuizQuestionRepository quizQuestionRepository;
    private final QuestionOptionRepository questionOptionRepository;
    private final BookmarkRepository bookmarkRepository;
    private final QuizSessionMapper quizSessionMapper;

    /** For the phone to correct by itself. Never use it for the questions of an open exam. */
    public List<QuizQuestionResponse> loadWithCorrections(Long studentId, List<Long> questionIds) {
        List<Question> questions = loadInOrder(questionIds);
        return quizSessionMapper.toQuizQuestions(
                questions, loadOptions(questionIds), loadBookmarks(studentId, questions), true);
    }

    /** SQL returns rows of an IN (...) in any order, so the wanted order is restored here. */
    List<Question> loadInOrder(List<Long> questionIds) {
        Map<Long, Question> byId = quizQuestionRepository.findAllForQuiz(questionIds).stream()
                .collect(Collectors.toMap(Question::getId, Function.identity()));
        return questionIds.stream().distinct().map(byId::get).filter(Objects::nonNull).toList();
    }

    /** Question id to its options, without the deleted ones. */
    Map<Long, List<QuestionOption>> loadOptions(List<Long> questionIds) {
        return questionOptionRepository.findByQuestion_IdInAndIsDeletedFalse(questionIds).stream()
                .sorted(Comparator.comparing(QuestionOption::getId))
                .collect(Collectors.groupingBy(option -> option.getQuestion().getId()));
    }

    /** Question id to the uuid of the student's bookmark. */
    Map<Long, String> loadBookmarks(Long studentId, List<Question> questions) {
        return bookmarkRepository
                .findByUser_IdAndQuestion_IdIn(studentId, questions.stream().map(Question::getId).toList())
                .stream()
                .collect(Collectors.toMap(bookmark -> bookmark.getQuestion().getId(), Bookmark::getUuid));
    }
}
