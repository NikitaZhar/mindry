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
import com.mindry.library.SectionRole;
import com.mindry.library.SectionService;

/** Загрузка файла вопросов главы. */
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
        when(sections.role(CHAPTER)).thenReturn(SectionRole.CHAPTER);
        when(sections.subtree(CHAPTER)).thenReturn(List.of(new OutlineNode(TENANTS, List.of()), new OutlineNode(CHECK, List.of())));
        when(sections.hasText(TENANTS.id())).thenReturn(true);
        when(sections.hasText(CHECK.id())).thenReturn(false);
        service = new QuizService(questions, sections, new ObjectMapper(),
                new TransactionTemplate(mock(PlatformTransactionManager.class)),
                Clock.fixed(Instant.parse("2026-11-27T10:00:00Z"), ZoneOffset.UTC));
    }

    private static Section section(long id, String title) {
        return new Section(id, new SectionPosition(10, id == CHAPTER ? null : CHAPTER, 0),
                new SectionHeading(SectionKind.TEXT, title, "text:" + id), new SectionNotes(null, List.of()), false);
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
                .isInstanceOf(QuizException.class).hasMessageContaining("«Schema» в главе нет");
        verify(questions, never()).save(anyLong(), anyInt(), any());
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
}
