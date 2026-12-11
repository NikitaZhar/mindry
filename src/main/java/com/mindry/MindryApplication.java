package com.mindry;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Точка входа Mindry: локальное веб-приложение, открывается в браузере на {@code http://localhost:8080}.
 * Перед запуском должна работать база из {@code compose.yaml}; схему при старте применяет Flyway.
 * <p>{@code @ConfigurationPropertiesScan} — Spring находит записи настроек с {@code @ConfigurationProperties}
 * (например, {@link com.mindry.library.PdfProperties}) и заполняет их из {@code application.yml}.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class MindryApplication {

    public static void main(String[] args) {
        SpringApplication.run(MindryApplication.class, args);
    }
}
