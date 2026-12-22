package com.mindry.prepared;

import java.nio.file.Path;
import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Настройки папки подготовленных разделов (§242) из {@code application.yml}, раздел {@code mindry.prepared}.
 *
 * @param dir   папка, куда ассистент кладёт ключевые понятия и вопросы раздела; относительный путь — от папки, где
 *              запущено приложение (корень проекта при {@code mvn spring-boot:run})
 * @param delay пауза между просмотрами папки
 */
@ConfigurationProperties("mindry.prepared")
public record PreparedProperties(Path dir, Duration delay) {
}
