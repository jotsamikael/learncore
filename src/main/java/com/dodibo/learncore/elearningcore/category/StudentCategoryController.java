package com.dodibo.learncore.elearningcore.category;

import com.dodibo.learncore.elearningcore.category.dto.StudentCategoryResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static com.dodibo.learncore.permission.PermissionCodes.TENANT_LESSON_PATH_READ;

@RestController
@RequestMapping("student/categories")
@RequiredArgsConstructor
@Tag(name = "Student Categories")
public class StudentCategoryController {

    private final StudentCategoryService studentCategoryService;

    @GetMapping
    @PreAuthorize("@authz.can('" + TENANT_LESSON_PATH_READ + "')")
    public ResponseEntity<List<StudentCategoryResponse>> getCategories() {
        return ResponseEntity.ok(studentCategoryService.getCategories());
    }
}
