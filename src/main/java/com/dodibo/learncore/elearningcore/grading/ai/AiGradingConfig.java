package com.dodibo.learncore.elearningcore.grading.ai;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

@Slf4j
@Configuration
public class AiGradingConfig {

    /** @param required true in production: without the key the app must not start, rather than never grade */
    @Bean
    public AiGrader aiGrader(
            @Value("${application.grading.mistral-api-key:}") String apiKey,
            @Value("${application.grading.mistral-model:mistral-5-nano}") String model,
            @Value("${application.grading.mistral-url:https://api.mistral.ai}") String url,
            @Value("${application.grading.required:false}") boolean required) {
        if (StringUtils.hasText(apiKey)) {
            log.info("Written answers are graded by {}", model);
            return new MistralGrader(url, apiKey.strip(), model);
        }
        if (required) {
            throw new IllegalStateException("application.grading.mistral-api-key is missing");
        }
        log.warn("No Mistral key: answers that need the AI wait until there is one.");
        return new NoAiGrader();
    }

    private static final class NoAiGrader implements AiGrader {

        @Override
        public boolean isConfigured() {
            return false;
        }

        @Override
        public AiGrade grade(AiGradingTask task) {
            throw new AiGradingException("No Mistral key");
        }
    }
}
