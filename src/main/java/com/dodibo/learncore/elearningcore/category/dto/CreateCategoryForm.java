package com.dodibo.learncore.elearningcore.category.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.web.multipart.MultipartFile;

@Getter
@Setter
public class CreateCategoryForm {

    @NotNull
    @NotBlank
    private String name;

    @NotNull
    @NotBlank
    private String slug;

    @NotNull
    @NotBlank
    private String description;

    private String parentUuid;

    private String languageUuid;

    @Schema(description = "A competency of its parent subject; false by default")
    private Boolean competency;

    @Schema(type = "string", format = "binary", description = "Category image file")
    private MultipartFile image;

    public CreateCategoryRequest toRequest() {
        return new CreateCategoryRequest(name, slug, description, parentUuid, languageUuid, competency);
    }
}
