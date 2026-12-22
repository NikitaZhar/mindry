package com.mindry.prepared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.InOrder;

import com.mindry.library.KeyConcepts;
import com.mindry.library.SectionService;
import com.mindry.quiz.QuizException;
import com.mindry.quiz.QuizService;

/** Папка подготовленных разделов (§242) без базы: сервисы — заглушки Mockito, папка — временная. */
class PreparedImportTest {

    @TempDir
    Path dir;

    private SectionService sections;
    private QuizService quiz;
    private PreparedImport prepared;

    @BeforeEach
    void setUp() {
        sections = mock(SectionService.class);
        quiz = mock(QuizService.class);
        prepared = new PreparedImport(new PreparedProperties(dir, Duration.ofSeconds(5)), sections, quiz);
    }

    @Test
    void conceptsBeforeQuestionsBothMovedToDoneOtherNamesIgnored() throws IOException {
        Files.writeString(dir.resolve("45.questions.json"), "{}");
        Files.writeString(dir.resolve("45.concepts.txt"), "class\nobject\n");
        Files.writeString(dir.resolve("45.questions.json.tmp"), "{");
        when(sections.saveConcepts(45, "class\nobject\n")).thenReturn(new KeyConcepts(List.of("class", "object")));

        prepared.scan();

        InOrder order = inOrder(sections, quiz);
        order.verify(sections).saveConcepts(45, "class\nobject\n");
        order.verify(quiz).load(45, "{}".getBytes());
        assertThat(dir.resolve("done/45.concepts.txt")).exists();
        assertThat(dir.resolve("done/45.questions.json")).exists();
        assertThat(dir.resolve("45.questions.json.tmp")).exists();      // не читается: пишется ещё
    }

    @Test
    void refusedFileGoesToFailedWithReasonAndIsNotRetried() throws IOException {
        Files.writeString(dir.resolve("46.questions.json"), "{}");
        when(quiz.load(anyLong(), any())).thenThrow(new QuizException(List.of("Нет вопросов.", "Неверный раздел.")));

        prepared.scan();
        prepared.scan();

        verify(quiz).load(46, "{}".getBytes());      // один раз: файл уже в failed/
        assertThat(dir.resolve("failed/46.questions.json")).exists();
        assertThat(Files.readString(dir.resolve("failed/46.questions.json.error.txt"))).isEqualTo("Нет вопросов.\nНеверный раздел.\n");
    }

    @Test
    void loadedAgainAfterFixRemovesOldReason() throws IOException {
        Files.createDirectories(dir.resolve("failed"));
        Files.writeString(dir.resolve("failed/47.concepts.txt.error.txt"), "старая причина\n");
        Files.writeString(dir.resolve("47.concepts.txt"), "void\n");
        when(sections.saveConcepts(47, "void\n")).thenReturn(new KeyConcepts(List.of("void")));

        prepared.scan();

        assertThat(dir.resolve("failed/47.concepts.txt.error.txt")).doesNotExist();
        assertThat(dir.resolve("done/47.concepts.txt")).exists();
        verify(quiz, never()).load(anyLong(), any());
    }
}
