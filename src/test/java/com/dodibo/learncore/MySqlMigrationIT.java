package com.dodibo.learncore;

import com.dodibo.learncore.elearningcore.category.Category;
import com.dodibo.learncore.elearningcore.category.CategoryRepository;
import com.dodibo.learncore.elearningcore.daily_quiz.DailyQuiz;
import com.dodibo.learncore.elearningcore.daily_quiz.DailyQuizRepository;
import com.dodibo.learncore.elearningcore.lesson.Lesson;
import com.dodibo.learncore.elearningcore.lesson.LessonRepository;
import com.dodibo.learncore.staff.Staff;
import com.dodibo.learncore.student.Student;
import com.dodibo.learncore.tenant.Tenant;
import com.dodibo.learncore.tenant.TenantRepository;
import com.dodibo.learncore.user.UserRepository;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Runs the Flyway migrations and MySQL-specific behaviour against a real MySQL server.
 * <p>
 * Opt-in, because it needs a MySQL server. It creates a throw-away database named
 * {@code learncore_it_<random>}, runs every migration on it, boots the app with
 * {@code ddl-auto=validate} (so entities and migrations must agree), runs the checks,
 * then drops that database. Other databases on the server are not touched.
 * <p>
 * Run with:
 * {@code mvnw test -Dskip.npm=true -Dtest=MySqlMigrationIT -Dit.mysql.url=jdbc:mysql://localhost:3306 -Dit.mysql.user=root -Dit.mysql.password=}
 */
@EnabledIfSystemProperty(named = "it.mysql.url", matches = ".+")
@SpringBootTest
@ActiveProfiles("test")
@DirtiesContext
class MySqlMigrationIT {

    private static final String SERVER_URL = System.getProperty("it.mysql.url", "");
    private static final String USER = System.getProperty("it.mysql.user", "root");
    private static final String PASSWORD = System.getProperty("it.mysql.password", "");
    private static final String DATABASE = "learncore_it_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);

    @DynamicPropertySource
    static void mysql(DynamicPropertyRegistry registry) throws Exception {
        execute("CREATE DATABASE " + DATABASE);
        registry.add("spring.datasource.url", () -> SERVER_URL + "/" + DATABASE);
        registry.add("spring.datasource.username", () -> USER);
        registry.add("spring.datasource.password", () -> PASSWORD);
        registry.add("spring.datasource.driver-class-name", () -> "com.mysql.cj.jdbc.Driver");
        registry.add("spring.flyway.enabled", () -> "true");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
    }

    @AfterAll
    static void dropDatabase() throws Exception {
        execute("DROP DATABASE IF EXISTS " + DATABASE);
    }

    private static void execute(String sql) throws Exception {
        try (Connection connection = DriverManager.getConnection(SERVER_URL + "/", USER, PASSWORD);
             Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    @Autowired Flyway flyway;
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate tx;
    @Autowired TenantRepository tenantRepository;
    @Autowired CategoryRepository categoryRepository;
    @Autowired LessonRepository lessonRepository;
    @Autowired DailyQuizRepository dailyQuizRepository;
    @Autowired UserRepository userRepository;

    @Test
    void allMigrationsAppliedAndEntitiesValidate() {
        // Reaching this point means Hibernate's ddl-auto=validate accepted the migrated schema.
        assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo("5");
        assertThat(flyway.info().pending()).isEmpty();
    }

    @Test
    void lessonPositionsShiftWithoutDuplicateKeyErrors() {
        Category category = newCategory();
        Long categoryId = category.getId();
        for (int position = 1; position <= 3; position++) {
            lessonRepository.save(lesson(category, position));
        }

        // The pre-fix query had no ORDER BY: MySQL checks the (category_id, position) key row by row and fails.
        assertThatThrownBy(() -> jdbc.update(
                "UPDATE lesson SET position = position + 1 WHERE category_id = ? AND position >= 1", categoryId))
                .isInstanceOf(DataIntegrityViolationException.class);

        tx.executeWithoutResult(s -> lessonRepository.incrementPositionsFrom(categoryId, 1));
        assertThat(positions(categoryId)).containsExactly(2, 3, 4);

        tx.executeWithoutResult(s -> lessonRepository.decrementPositionsAbove(categoryId, 1));
        assertThat(positions(categoryId)).containsExactly(1, 2, 3);
    }

    @Test
    void duplicateDailyQuizForSameDateIsRejectedByTheDatabase() {
        Tenant tenant = newCategory().getTenant();
        LocalDate date = LocalDate.of(2026, 1, 15);
        dailyQuizRepository.saveAndFlush(DailyQuiz.builder().tenant(tenant).quizDate(date).build());

        assertThatThrownBy(() -> dailyQuizRepository.saveAndFlush(
                DailyQuiz.builder().tenant(tenant).quizDate(date).build()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void studentSavedLikeRegistrationIsStoredAsFree() {
        Student student = userRepository.saveAndFlush(Student.builder()
                .tenant(newCategory().getTenant())
                .firstname("Test")
                .lastname("Student")
                .email("student-" + UUID.randomUUID() + "@test.local")
                .username("student")
                .password("x")
                .accountLocked(true)
                .roles(List.of())
                .build());

        String subscription = jdbc.queryForObject(
                "SELECT subscription_type FROM students WHERE id = ?", String.class, student.getId());
        assertThat(subscription).isEqualTo("FREE");
    }

    @Test
    void emailIsUniquePerTenantAndAmongPlatformUsers() {
        String email = "shared-" + UUID.randomUUID() + "@test.local";
        Tenant first = newCategory().getTenant();
        Tenant second = newCategory().getTenant();

        for (Tenant tenant : new Tenant[]{first, second, null}) {
            userRepository.saveAndFlush(staff(tenant, email));
            assertThatThrownBy(() -> userRepository.saveAndFlush(staff(tenant, email)))
                    .isInstanceOf(DataIntegrityViolationException.class);
        }
        assertThat(userRepository.findAllByEmailIgnoreCase(email)).hasSize(3);
    }

    private static Staff staff(Tenant tenant, String email) {
        return Staff.builder().tenant(tenant).firstname("Test").lastname("Staff").email(email)
                .password("x").roles(List.of()).build();
    }

    private Category newCategory() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        Tenant tenant = tenantRepository.save(Tenant.builder()
                .slug("tenant-" + suffix)
                .name("Tenant " + suffix)
                .build());
        return categoryRepository.save(Category.builder()
                .tenant(tenant)
                .name("Category " + suffix)
                .slug("category-" + suffix)
                .build());
    }

    private static Lesson lesson(Category category, int position) {
        return Lesson.builder()
                .tenant(category.getTenant())
                .category(category)
                .title("Lesson " + position)
                .content("content")
                .position(position)
                .build();
    }

    private List<Integer> positions(Long categoryId) {
        return jdbc.queryForList(
                "SELECT position FROM lesson WHERE category_id = ? AND is_deleted = false ORDER BY position",
                Integer.class, categoryId);
    }
}
