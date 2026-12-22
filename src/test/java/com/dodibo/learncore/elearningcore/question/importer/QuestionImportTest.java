package com.dodibo.learncore.elearningcore.question.importer;

import com.dodibo.learncore.config.ApiPaths;
import com.dodibo.learncore.elearningcore.category.Category;
import com.dodibo.learncore.elearningcore.category.CategoryRepository;
import com.dodibo.learncore.elearningcore.language.Language;
import com.dodibo.learncore.elearningcore.language.LanguageRepository;
import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.elearningcore.question.QuestionRepository;
import com.dodibo.learncore.elearningcore.question.enums.GradingStrategy;
import com.dodibo.learncore.elearningcore.question.enums.QuestionType;
import com.dodibo.learncore.elearningcore.question_option.QuestionOption;
import com.dodibo.learncore.elearningcore.question_option.QuestionOptionRepository;
import com.dodibo.learncore.permission.PermissionCodes;
import com.dodibo.learncore.staff.Staff;
import com.dodibo.learncore.tenant.Tenant;
import com.dodibo.learncore.tenant.TenantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Goes through HTTP, security, conversion and the (H2) database. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class QuestionImportTest {

    private static final String CHOICE_HEADER =
            "category;question_type;difficulty;question_text;option_1;option_2;option_3;correct_options\n";
    private static final String WRITTEN_HEADER = "category;question_type;difficulty;question_text;reference_answer;"
            + "grading_strategy;maximum_score;similarity_threshold;criterion_1_title;criterion_1_score;"
            + "criterion_1_description;criterion_1_keywords\n";

    @Autowired MockMvc mockMvc;
    @Autowired TenantRepository tenantRepository;
    @Autowired LanguageRepository languageRepository;
    @Autowired CategoryRepository categoryRepository;
    @Autowired QuestionRepository questionRepository;
    @Autowired QuestionOptionRepository optionRepository;

    private Tenant tenant;

    @BeforeEach
    void createTenant() {
        tenant = newTenant();
        newCategory(tenant, "Calcul", "calcul");
    }

    @Test
    void templateImportsEveryQuestionTypeAndStrategy() throws Exception {
        byte[] template = mockMvc.perform(get(ApiPaths.BASE + "/questions/import/template").with(staff(tenant)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        String csv = new String(template, StandardCharsets.UTF_8).replace("your-category-slug", "calcul");

        importCsv(csv).andExpect(status().isOk())
                .andExpect(jsonPath("$.errors", hasSize(0)))
                .andExpect(jsonPath("$.importedCount").value(9));

        List<Question> questions = questions();
        assertThat(questions).extracting(Question::getQuestionType).contains(QuestionType.values());
        assertThat(questions).filteredOn(q -> q.getWrittenAnswerConfig() != null)
                .extracting(q -> q.getWrittenAnswerConfig().getGradingStrategy()).contains(GradingStrategy.values());

        // The same file again adds nothing.
        importCsv(csv).andExpect(jsonPath("$.importedCount").value(0))
                .andExpect(jsonPath("$.skippedRows", hasSize(9)));
        assertThat(questions()).hasSize(9);
    }

    @Test
    void severalCorrectOptionsAreStored() throws Exception {
        importCsv(CHOICE_HEADER + "Calcul;mcq;Easy;Premiers ?;2;9;11;A|3").andExpect(jsonPath("$.importedCount").value(1));
        assertThat(options()).filteredOn(QuestionOption::isCorrect)
                .extracting(QuestionOption::getOptionText).containsExactlyInAnyOrder("<p>2</p>", "<p>11</p>");
    }

    @Test
    void trueOrFalseOptionsCanBeOmitted() throws Exception {
        importCsv(CHOICE_HEADER + "calcul;TRUE_OR_FALSE;EASY;2 est pair;;;;Vrai")
                .andExpect(jsonPath("$.importedCount").value(1));
        assertThat(options()).filteredOn(QuestionOption::isCorrect)
                .extracting(QuestionOption::getOptionText).containsExactly("<p>Vrai</p>");
    }

    @Test
    void oneBadRowPreventsTheWholeImportAndEveryErrorIsListed() throws Exception {
        importCsv(CHOICE_HEADER
                + "calcul;MCQ;EASY;Valide ?;a;b;;1\n"
                + "inconnue;QCM;EASY;;a;b;;1\n"
                + "calcul;MCQ;EASY;Pas de reponse ?;a;b;;3\n"
                + "calcul;MCQ;EASY;Trop de cellules ?;a;b;c;1;d\n")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.importedCount").value(0))
                .andExpect(jsonPath("$.errors[*].row").value(org.hamcrest.Matchers.contains(3, 3, 3, 4, 5)))
                .andExpect(jsonPath("$.errors[*].column", hasItem("correct_options")))
                .andExpect(jsonPath("$.errors[4].message", containsString("double quotes")));
        assertThat(questions()).isEmpty();
    }

    @Test
    void gradingRulesOfTheFormAlsoApplyToTheImport() throws Exception {
        importCsv(WRITTEN_HEADER
                + "calcul;STRUCTURAL;EASY;q1;r;Keyword Match;1;;t;4;d;k\n"
                + "calcul;STRUCTURAL;EASY;q2;r;RUBRIC;1;;t;1;d;\n"
                + "calcul;STRUCTURAL;EASY;q3;r;SEMANTIC_SIMILARITY;1;;;;;\n"
                + "calcul;STRUCTURAL;EASY;q4;r;EXACT_MATCH;1,255;;;;;\n")
                .andExpect(jsonPath("$.errors", hasSize(4)))
                .andExpect(jsonPath("$.errors[0].message", containsString("must equal maximum_score")))
                .andExpect(jsonPath("$.errors[1].message", containsString("not RUBRIC")))
                .andExpect(jsonPath("$.errors[2].message", containsString("similarity_threshold")))
                .andExpect(jsonPath("$.errors[3].column").value("maximum_score"));
    }

    @Test
    void imagesMustBeWebAddresses() throws Exception {
        String header = "category;question_type;difficulty;question_text;question_image_url;correct_options\n";
        importCsv(header + "calcul;TRUE_OR_FALSE;EASY;q;javascript:alert(1);1")
                .andExpect(jsonPath("$.errors[0].column").value("question_image_url"));
        importCsv(header + "calcul;TRUE_OR_FALSE;EASY;q;https://example.com/a.png;1")
                .andExpect(jsonPath("$.importedCount").value(1));
        assertThat(questions().getFirst().getImageUrl()).isEqualTo("https://example.com/a.png");
    }

    @Test
    void categoriesOfAnotherTenantAreNotVisible() throws Exception {
        newCategory(newTenant(), "Secret", "secret");
        importCsv(CHOICE_HEADER + "secret;MCQ;EASY;q;a;b;;1")
                .andExpect(jsonPath("$.errors[0].message", containsString("does not exist")));
    }

    @Test
    void categoriesSharingANameNeedTheSlug() throws Exception {
        newCategory(tenant, "Calcul", "calcul-2");
        importCsv(CHOICE_HEADER + "CALCUL;MCQ;EASY;q;a;b;;1").andExpect(jsonPath("$.importedCount").value(1));
        newCategory(tenant, "Logique", "logique-1");
        newCategory(tenant, "Logique", "logique-2");
        importCsv(CHOICE_HEADER + "Logique;MCQ;EASY;q;a;b;;1")
                .andExpect(jsonPath("$.errors[0].message", containsString("logique-1, logique-2")));
    }

    @Test
    void spacesStoredAroundASlugAreIgnored() throws Exception {
        newCategory(tenant, " Résolution", " resolution-de-problèmes");
        importCsv(CHOICE_HEADER + "resolution-de-problèmes;MCQ;EASY;q;a;b;;1")
                .andExpect(jsonPath("$.importedCount").value(1));
    }

    @Test
    void permissionIsRequired() throws Exception {
        mockMvc.perform(multipart(ApiPaths.BASE + "/questions/import").file(file("x")).with(staff(tenant, "OTHER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void unreadableFileIsABadRequest() throws Exception {
        importCsv("foo;bar\n1;2").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("Missing")));
    }

    private ResultActions importCsv(String csv) throws Exception {
        return mockMvc.perform(multipart(ApiPaths.BASE + "/questions/import").file(file(csv)).with(staff(tenant)));
    }

    private static MockMultipartFile file(String csv) {
        return new MockMultipartFile("file", "questions.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));
    }

    private List<Question> questions() {
        return questionRepository.findAll().stream()
                .filter(q -> q.getTenant().getId().equals(tenant.getId())).toList();
    }

    private List<QuestionOption> options() {
        return optionRepository.findByQuestion_IdInAndIsDeletedFalse(questions().stream().map(Question::getId).toList());
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor staff(Tenant tenant) {
        return staff(tenant, PermissionCodes.TENANT_QUESTION_CREATE);
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor staff(Tenant tenant, String permission) {
        Staff staff = Staff.builder().tenant(tenant).build();
        return authentication(new UsernamePasswordAuthenticationToken(
                staff, null, AuthorityUtils.createAuthorityList(permission)));
    }

    private Tenant newTenant() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        return tenantRepository.save(Tenant.builder().slug("tenant-" + suffix).name("Tenant " + suffix).build());
    }

    private void newCategory(Tenant owner, String name, String slug) {
        Language french = languageRepository.findAll().stream()
                .filter(l -> l.getTenant().getId().equals(owner.getId())).findFirst()
                .orElseGet(() -> languageRepository.save(
                        Language.builder().tenant(owner).name("Français").code("fr").build()));
        categoryRepository.save(Category.builder().tenant(owner).language(french).name(name).slug(slug).build());
    }
}
