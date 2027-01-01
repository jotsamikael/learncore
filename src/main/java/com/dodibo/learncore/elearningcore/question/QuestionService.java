package com.dodibo.learncore.elearningcore.question;

import com.dodibo.learncore.elearningcore.question.dto.CreateQuestionDto;
import com.dodibo.learncore.elearningcore.question.dto.FindQuestionQuery;
import com.dodibo.learncore.elearningcore.question.dto.GetQuestionResponse;
import com.dodibo.learncore.elearningcore.question.dto.MoveQuestionsRequest;
import com.dodibo.learncore.elearningcore.question.dto.UpdateQuestionDto;
import org.springframework.data.domain.Page;
import org.springframework.web.multipart.MultipartFile;

public interface QuestionService {

    GetQuestionResponse createQuestion(CreateQuestionDto request, MultipartFile image);

    Page<GetQuestionResponse> getQuestions(FindQuestionQuery query);

    GetQuestionResponse getQuestion(String uuid);

    GetQuestionResponse updateQuestion(String uuid, UpdateQuestionDto request, MultipartFile image);

    /** Moves all the questions to the category, or none if one of them is not found. */
    void moveQuestions(MoveQuestionsRequest request);

    void deleteQuestion(String uuid);
}
