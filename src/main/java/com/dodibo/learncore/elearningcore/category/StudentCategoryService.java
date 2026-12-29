package com.dodibo.learncore.elearningcore.category;

import com.dodibo.learncore.elearningcore.category.dto.StudentCategoryResponse;

import java.util.List;

public interface StudentCategoryService {

    List<StudentCategoryResponse> getCategories();
}
