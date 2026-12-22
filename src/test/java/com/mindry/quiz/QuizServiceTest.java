package com.mindry.quiz;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mindry.library.OutlineNode;
import com.mindry.library.Section;
import com.mindry.library.SectionHeading;
import com.mindry.library.SectionKind;
import com.mindry.library.SectionNotes;
import com.mindry.library.SectionPosition;
import com.mindry.library.SectionService;

/** Загрузка файла вопросов блока и правила флажка «Вопросы». */
class QuizServiceTest {

    private static final long CHAPTER = 1;
    private static final Section TENANTS = section(2, "Microsoft Entra Tenants");
    private static final Section CHECK = section(3, "Knowledge check");

    private QuizRepository questions;
    private SectionService sections;
    private QuizService service;

    @BeforeEach
    void setUp() {
        questions = mock(QuizRepository.class);
        sections = mock(SectionService.class);
        when(sections.section(CHAPTER)).thenReturn(section(CHAPTER, "Understand Microsoft Entra ID"));
        when(sections.subtree(CHAPTER)).thenReturn(List.of(new OutlineNode(TENANTS, List.of()), new OutlineNode(CHECK, List.of())));
        when(sections.hasText(TENANTS.id())).thenReturn(true);
        when(sections.hasText(CHECK.id())).thenReturn(false);
        service = new QuizService(questions, sections, new ObjectMapper(),
                new TransactionTemplate(mock(PlatformTransactionManager.class)),
                Clock.fixed(Instant.parse("2026-11-27T10:00:00Z"), ZoneOffset.UTC));
    }

    private static Section section(long id, String title) {
        // У главы — флажок «Вопросы».
        return new Section(id, new SectionPosition(10, id == CHAPTER ? null : CHAPTER, 0),
                new SectionHeading(SectionKind.TEXT, title, "text:" + id), new SectionNotes(null),
                new Section.Flags(true, id == CHAPTER));
    }

    private static byte[] file(String chapter, String section) {
        return ("""
                {"chapter": "%s", "questions": [{"section": "%s", "question": "What does a tenant represent?",
                 "options": ["An individual Entra instance", "A single Azure subscription",
                             "A resource group for identities"], "answer": [0],
                 "explanation": "A tenant is an individual Microsoft Entra instance."}]}
                """.formatted(chapter, section)).getBytes(StandardCharsets.UTF_8);
    }

    @Test
    void goodFileIsSavedAndOtherQuestionsRemoved() {
        int count = service.load(CHAPTER, file("Understand Microsoft Entra ID", "microsoft entra tenants"));

        assertThat(count).isEqualTo(1);
        verify(questions).save(org.mockito.ArgumentMatchers.eq(CHAPTER), org.mockito.ArgumentMatchers.eq(0), any());
        verify(questions).deleteOthers(CHAPTER, List.of("What does a tenant represent?"));
    }

    @Test
    void otherChapterAndUnknownSectionAreRefused() {
        assertThatThrownBy(() -> service.load(CHAPTER, file("Another chapter", "Microsoft Entra Tenants")))
                .isInstanceOf(QuizException.class).hasMessageContaining("Another chapter");
        assertThatThrownBy(() -> service.load(CHAPTER, file("Understand Microsoft Entra ID", "Schema")))
                .isInstanceOf(QuizException.class).hasMessageContaining("«Schema» в блоке нет");
        verify(questions, never()).save(anyLong(), anyInt(), any());
    }

    @Test
    void questionOnBlockOwnTitleIsAccepted() {
        when(sections.hasText(TENANTS.id())).thenReturn(false);

        int count = service.load(CHAPTER, file("Understand Microsoft Entra ID", "understand microsoft entra id"));

        assertThat(count).isEqualTo(1);
        verify(questions).save(org.mockito.ArgumentMatchers.eq(CHAPTER), org.mockito.ArgumentMatchers.eq(0), any());
    }

    @Test
    void sectionWithTextButNoQuestionsIsRefused() {
        Section schema = section(4, "Microsoft Entra Schema");
        when(sections.subtree(CHAPTER)).thenReturn(List.of(new OutlineNode(TENANTS, List.of()), new OutlineNode(schema, List.of())));
        when(sections.hasText(schema.id())).thenReturn(true);

        assertThatThrownBy(() -> service.load(CHAPTER, file("Understand Microsoft Entra ID", "Microsoft Entra Tenants")))
                .isInstanceOf(QuizException.class).hasMessageContaining("К разделу «Microsoft Entra Schema» нет вопросов");
    }

    @Test
    void notJsonIsRefused() {
        assertThatThrownBy(() -> service.load(CHAPTER, "not json".getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(QuizException.class).hasMessageContaining("JSON");
    }

    @Test
    void nodeWithoutFlagHasNoQuestions() {
        when(sections.section(TENANTS.id())).thenReturn(TENANTS);

        assertThatThrownBy(() -> service.session(TENANTS.id()))
                .isInstanceOf(QuizException.class).hasMessageContaining("нет блока вопросов");
    }

    @Test
    void flagInsideBlockOrWithoutTextIsRefused() {
        Section chapter = section(CHAPTER, "Understand Microsoft Entra ID");
        when(sections.section(TENANTS.id())).thenReturn(TENANTS);
        when(sections.blockOf(TENANTS.id())).thenReturn(java.util.Optional.of(chapter));
        assertThatThrownBy(() -> service.addBlock(TENANTS.id()))
                .isInstanceOf(QuizException.class).hasMessageContaining("уже в блоке вопросов «Understand Microsoft Entra ID»");

        when(sections.section(CHECK.id())).thenReturn(CHECK);
        when(sections.blockOf(CHECK.id())).thenReturn(java.util.Optional.empty());
        when(sections.hasTextIn(CHECK.id())).thenReturn(false);
        assertThatThrownBy(() -> service.addBlock(CHECK.id()))
                .isInstanceOf(QuizException.class).hasMessageContaining("нет текста для вопросов");
        verify(sections, never()).setQuiz(anyLong(), org.mockito.ArgumentMatchers.anyBoolean());
    }

    @Test
    void refusedFlagRollsBackSavedText() {
        PlatformTransactionManager manager = mock(PlatformTransactionManager.class);
        QuizService saving = new QuizService(questions, sections, new ObjectMapper(), new TransactionTemplate(manager),
                Clock.fixed(Instant.parse("2026-11-27T10:00:00Z"), ZoneOffset.UTC));
        when(sections.section(CHECK.id())).thenReturn(CHECK);
        when(sections.blockOf(CHECK.id())).thenReturn(java.util.Optional.empty());
        when(sections.hasTextIn(CHECK.id())).thenReturn(false);

        assertThatThrownBy(() -> saving.saveNode(CHECK.id(), "# Knowledge check", true))
                .isInstanceOf(QuizException.class).hasMessageContaining("нет текста для вопросов");

        verify(sections).saveSection(CHECK.id(), "# Knowledge check");
        verify(manager).rollback(any());
        verify(manager, never()).commit(any());
        verify(sections, never()).setQuiz(anyLong(), org.mockito.ArgumentMatchers.anyBoolean());
    }

    @Test
    void flagAboveBlocksGathersTheirQuestions() {
        Section part = new Section(5, new SectionPosition(10, null, 0),
                new SectionHeading(SectionKind.PART, "Identities", "part:5"), new SectionNotes(null));
        Section chapter = section(CHAPTER, "Understand Microsoft Entra ID");
        when(sections.section(5)).thenReturn(part);
        when(sections.blockOf(5)).thenReturn(java.util.Optional.empty());
        when(sections.hasTextIn(5)).thenReturn(true);
        when(sections.blocksBelow(5)).thenReturn(List.of(chapter));

        service.addBlock(5);

        verify(questions).moveBlock(CHAPTER, 5);
        verify(sections).setQuiz(CHAPTER, false);
        verify(sections).setQuiz(5, true);
    }

    @Test
    void splitMovesQuestionsToSectionsOfTheirHeadingsAndDeletesQuestionsAboutOwnText() {
        Section users = section(6, "Users");
        when(sections.splitTargets(CHAPTER)).thenReturn(List.of(TENANTS));
        when(sections.subtree(TENANTS.id())).thenReturn(List.of(new OutlineNode(users, List.of())));
        when(questions.findByBlock(CHAPTER)).thenReturn(List.of(question(20, "Microsoft Entra Tenants"),
                question(21, "users"), question(22, "Understand Microsoft Entra ID")));

        int removed = service.splitBlock(CHAPTER);

        assertThat(removed).isEqualTo(1);
        verify(questions).moveQuestion(20, TENANTS.id(), 0);
        verify(questions).moveQuestion(21, TENANTS.id(), 1);
        verify(questions).delete(22);
        verify(sections).setQuiz(TENANTS.id(), true);
        verify(sections).setQuiz(CHAPTER, false);
    }

    @Test
    void removingFlagDeletesQuestions() {
        service.removeBlock(CHAPTER);

        verify(questions).deleteBlock(CHAPTER);
        verify(sections).setQuiz(CHAPTER, false);
    }

    private static QuizQuestion question(long id, String sectionTitle) {
        return new QuizQuestion(id, CHAPTER,
                new QuizFile.Item(sectionTitle, "Question " + id + "?", List.of("A", "B"), List.of(0), "Because."), null,
                new QuizQuestion.Repetition(0, null));
    }

    @Test
    void blockStateTellsWhatToDoNow() {
        java.time.LocalDateTime now = java.time.LocalDateTime.of(2026, 11, 27, 10, 0);

        BlockState fresh = new BlockState(5, 0, 5, null);
        BlockState due = new BlockState(5, 5, 2, now);
        BlockState later = new BlockState(5, 5, 0, now.plusHours(12));

        assertThat(fresh.toLearn()).isTrue();
        assertThat(fresh.toRepeat()).isFalse();
        assertThat(due.toRepeat()).isTrue();
        assertThat(due.toLearn()).isFalse();
        assertThat(later.toRepeat() || later.toLearn()).isFalse();
        assertThat(BlockState.EMPTY.toLearn() || BlockState.EMPTY.toRepeat()).isFalse();
        // Без разделов базу не спрашивают: «in ()» — ошибка SQL.
        assertThat(service.states(java.util.Set.of())).isEmpty();
        org.mockito.Mockito.verifyNoInteractions(questions);
    }

    @Test
    void loadIntoSectionWithoutQuestionsMakesItBlockUnlessSectionsBelowHaveTheirOwn() {
        when(sections.section(TENANTS.id())).thenReturn(TENANTS);
        when(sections.blockOf(TENANTS.id())).thenReturn(java.util.Optional.empty());
        when(sections.hasTextIn(TENANTS.id())).thenReturn(true);
        when(sections.subtree(TENANTS.id())).thenReturn(List.of());
        byte[] file = file("Microsoft Entra Tenants", "Microsoft Entra Tenants");
        when(sections.blocksBelow(TENANTS.id())).thenReturn(List.of(CHECK));

        assertThatThrownBy(() -> service.load(TENANTS.id(), file))
                .isInstanceOf(QuizException.class).hasMessageContaining("уже есть у разделов под").hasMessageContaining("«Knowledge check»");
        verify(sections, never()).setQuiz(anyLong(), org.mockito.ArgumentMatchers.anyBoolean());

        when(sections.blocksBelow(TENANTS.id())).thenReturn(List.of());
        assertThat(service.load(TENANTS.id(), file)).isEqualTo(1);
        verify(sections).setQuiz(TENANTS.id(), true);
    }

    @Test
    void editedQuestionFollowsRulesAndKeepsItsSection() {
        when(questions.findById(20)).thenReturn(java.util.Optional.of(question(20, "Users")));
        when(questions.findByBlock(CHAPTER)).thenReturn(List.of(question(20, "Users"), question(21, "Users")));

        service.edit(20, new QuizFile.Item(null, " Which one\r\nis right? ", List.of("A", " C "), List.of(1), " Because. "));

        verify(questions).update(20, new QuizFile.Item("Users", "Which one is right?", List.of("A", "C"), List.of(1), "Because."));
        assertThatThrownBy(() -> service.edit(20, new QuizFile.Item(null, "question 21?", List.of("A", "C"), List.of(), "")))
                .isInstanceOfSatisfying(QuizException.class, refused -> assertThat(refused.problems())
                        .containsExactly("нет пояснения", "номера верных вариантов неверны", "такой вопрос уже есть"));
    }

    @Test
    void editKeepsLinesOfCodeInQuestion() {
        when(questions.findById(20)).thenReturn(java.util.Optional.of(question(20, "Users")));
        when(questions.findByBlock(CHAPTER)).thenReturn(List.of(question(20, "Users")));

        service.edit(20, new QuizFile.Item(null, "Look:\r\n```\r\nint a;\r\n  int b;\r\n```\r\nWhat is a?", List.of("A", "C"), List.of(1), "Because."));

        verify(questions).update(20, new QuizFile.Item("Users", "Look:\n```\nint a;\n  int b;\n```\nWhat is a?",
                List.of("A", "C"), List.of(1), "Because."));
    }
}
