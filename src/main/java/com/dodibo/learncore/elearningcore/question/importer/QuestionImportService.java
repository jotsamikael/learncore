package com.dodibo.learncore.elearningcore.question.importer;

import com.dodibo.learncore.elearningcore.question.importer.dto.QuestionImportResponse;
import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

public interface QuestionImportService {

    QuestionImportResponse importQuestions(MultipartFile file);

    Resource getTemplate();
}
