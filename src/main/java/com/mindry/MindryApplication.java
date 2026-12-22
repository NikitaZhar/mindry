package com.mindry;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Точка входа Mindry: локальное веб-приложение, открывается в браузере на {@code http://localhost:8080}.
 * Перед запуском должна работать база из {@code compose.yaml}; схему при старте применяет Flyway.
 * <p>{@code @ConfigurationPropertiesScan} — Spring находит записи настроек с {@code @ConfigurationProperties}
 * (например, {@link com.mindry.library.PdfProperties}) и заполняет их из {@code application.yml}.
 * <p>{@code @EnableScheduling} — Spring вызывает методы с {@code @Scheduled} по расписанию в своём фоновом потоке:
 * просмотр папки подготовленных разделов ({@link com.mindry.prepared.PreparedImport}, §242).
 */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class MindryApplication {

    public static void main(String[] args) {
        SpringApplication.run(MindryApplication.class, args);
    }
}
