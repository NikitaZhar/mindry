package com.mindry.prepared;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.mindry.library.KeyConcepts;
import com.mindry.library.SectionNotFoundException;
import com.mindry.library.SectionService;
import com.mindry.quiz.QuizException;
import com.mindry.quiz.QuizService;

/**
 * Папка подготовленных разделов (§242): ассистент не достаёт до базы и до приложения, но пишет в папку проекта — сюда
 * он кладёт ключевые понятия и вопросы раздела, а приложение загружает их теми же методами и с теми же проверками, что
 * окно «Подготовить» ({@link SectionService#saveConcepts}) и загрузка файла вопросов ({@link QuizService#load}).
 * <p>Файлы: {@code N.concepts.txt} — термин в строке, {@code N.questions.json} — формат страницы «Вопросы»; {@code N} —
 * номер раздела (стоит в начале скачанного текста раздела, {@code <!-- mindry:section N -->}). Другие имена не
 * читаются — ассистент пишет файл под временным именем и переименовывает, чтобы недописанный файл не попал в загрузку.
 * Понятия раздела загружаются раньше его вопросов. Загруженный файл уходит в {@code done/}, отказ — в {@code failed/}
 * с причиной рядом ({@code N.questions.json.error.txt}); прежний отказ того же файла удаляется.
 */
@Component
public class PreparedImport {

    /** Загружаемый файл: номер раздела и вид; понятия ({@code concepts}) по имени идут раньше вопросов. */
    static final Pattern FILE = Pattern.compile("(\\d+)\\.(concepts\\.txt|questions\\.json)");

    static final String DONE = "done";
    static final String FAILED = "failed";
    static final String ERROR_SUFFIX = ".error.txt";

    private static final Logger log = LoggerFactory.getLogger(PreparedImport.class);

    private final PreparedProperties properties;
    private final SectionService sections;
    private final QuizService quiz;

    public PreparedImport(PreparedProperties properties, SectionService sections, QuizService quiz) {
        this.properties = properties;
        this.sections = sections;
        this.quiz = quiz;
    }

    /**
     * Просматривает папку и загружает найденные файлы — по паузе {@code mindry.prepared.delay} после конца прошлого
     * просмотра. Папки нет — создаётся. Сбой чтения папки — в журнал, следующий просмотр — по расписанию.
     */
    @Scheduled(fixedDelayString = "${mindry.prepared.delay}")
    public void scan() {
        Path dir = properties.dir();
        try {
            Files.createDirectories(dir);
            List<Path> files;
            try (Stream<Path> listed = Files.list(dir)) {
                files = listed.filter(file -> FILE.matcher(file.getFileName().toString()).matches())
                        .sorted(Comparator.comparing(file -> file.getFileName().toString())).toList();
            }
            for (Path file : files) {
                load(dir, file);
            }
        } catch (IOException failure) {
            log.warn("Папка подготовленных разделов {} не прочитана: {}", dir.toAbsolutePath(), failure.getMessage());
        }
    }

    private void load(Path dir, Path file) throws IOException {
        String name = file.getFileName().toString();
        Matcher matcher = FILE.matcher(name);
        if (!matcher.matches()) {
            return;
        }
        long sectionId = Long.parseLong(matcher.group(1));
        String problem = null;
        try {
            byte[] content = Files.readAllBytes(file);
            if (matcher.group(2).startsWith("concepts")) {
                int terms = sections.saveConcepts(sectionId, new String(content, StandardCharsets.UTF_8)).terms().size();
                log.info("Раздел {}: ключевых понятий {}", sectionId, terms);
            } else {
                log.info("Раздел {}: вопросов {}", sectionId, quiz.load(sectionId, content));
            }
        } catch (KeyConcepts.Invalid | SectionNotFoundException refused) {
            problem = refused.getMessage();
        } catch (QuizException refused) {
            problem = String.join("\n", refused.problems());
        }
        Path target = Files.createDirectories(dir.resolve(problem == null ? DONE : FAILED));
        Files.move(file, target.resolve(name), StandardCopyOption.REPLACE_EXISTING);
        Path error = dir.resolve(FAILED).resolve(name + ERROR_SUFFIX);
        if (problem == null) {
            Files.deleteIfExists(error);
        } else {
            Files.writeString(error, problem + "\n");
            log.warn("Раздел {}: {} не загружен: {}", sectionId, name, problem);
        }
    }
}
