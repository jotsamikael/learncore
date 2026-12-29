package com.dodibo.learncore.notification.push;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.UUID;

@Slf4j
@Configuration
public class PushConfig {

    /**
     * @param credentialsPath the JSON key file; a relative path starts from the folder the app is launched in
     * @param required        true in production: without the key the app must not start, rather than send nothing
     */
    @Bean
    public PushSender pushSender(
            @Value("${application.firebase.credentials-path:}") String credentialsPath,
            @Value("${application.firebase.required:false}") boolean required,
            Clock clock) throws IOException {
        Path file = StringUtils.hasText(credentialsPath)
                ? Path.of(credentialsPath).toAbsolutePath().normalize() : null;
        if (file == null || !Files.isRegularFile(file)) {
            if (required) {
                throw new IllegalStateException("Firebase key not found: " + file);
            }
            log.warn("Firebase key not found: {}. Notifications are only written in the log.", file);
            return new LogPushSender();
        }
        try (InputStream key = Files.newInputStream(file)) {
            FirebaseOptions options = FirebaseOptions.builder()
                    .setCredentials(GoogleCredentials.fromStream(key))
                    .setConnectTimeout(10_000)
                    .setReadTimeout(20_000)
                    .build();
            log.info("Notifications are sent with Firebase");
            // A name of its own: Firebase refuses the same name twice in one JVM, as after a devtools restart
            return new FirebasePushSender(FirebaseApp.initializeApp(options, "learncore-" + UUID.randomUUID()), clock);
        }
    }
}
