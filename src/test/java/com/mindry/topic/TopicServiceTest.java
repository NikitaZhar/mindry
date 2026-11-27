package com.mindry.topic;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mindry.library.PageEntry;
import com.mindry.library.Section;
import com.mindry.library.SectionHeading;
import com.mindry.library.SectionKind;
import com.mindry.library.SectionNotFoundException;
import com.mindry.library.SectionNotes;
import com.mindry.library.SectionPosition;
import com.mindry.library.SectionRole;
import com.mindry.library.SectionService;
import com.mindry.library.Source;
import com.mindry.library.SourceCard;
import com.mindry.library.SourceKind;
import com.mindry.library.SourceService;
import com.mindry.library.TechnologyGroup;

/** Состав темы: загрузка из файла и выгрузка для чата. */
class TopicServiceTest {

    private static final long TOPIC = 1;
    private static final Source BOOK = new Source(7, new SourceCard("Pro Spring Boot 4", SourceKind.BOOK, "Spring", "4", null),
            LocalDate.of(2026, 11, 27));
    private static final Section WEB = new Section(70, new SectionPosition(7, null, 2),
            new SectionHeading(SectionKind.TEXT, "Web Development with Spring Boot", "text:70"), new SectionNotes(null, List.of()), false);

    private TopicRepository topics;
    private SectionService sections;
    private TopicService service;

    @BeforeEach
    void setUp() {
        topics = mock(TopicRepository.class);
        sections = mock(SectionService.class);
        SourceService sources = mock(SourceService.class);
        when(topics.findById(TOPIC)).thenReturn(Optional.of(new Topic(TOPIC, "REST API на Spring Boot")));
        when(sections.section(70)).thenReturn(WEB);
        when(sections.section(99)).thenThrow(new SectionNotFoundException(99));
        when(sources.get(7)).thenReturn(BOOK);
        when(sources.groupedByTechnology()).thenReturn(List.of(new TechnologyGroup("Spring", List.of(BOOK))));
        when(sections.pageOutline(7)).thenReturn(List.of(new PageEntry(WEB, SectionRole.CHAPTER, 0)));
        when(topics.insertBlock(anyLong(), anyInt(), any())).thenReturn(100L, 101L);
        service = new TopicService(topics, sections, sources, new ObjectMapper(),
                new TransactionTemplate(mock(PlatformTransactionManager.class)));
    }

    private static byte[] file(String json) {
        return json.getBytes(StandardCharsets.UTF_8);
    }

    @Test
    void compositionReplacesBlocksWithLibraryAndExternalItems() {
        int count = service.load(TOPIC, file("""
                {"topic": "REST API на Spring Boot", "blocks": [
                  {"title": "1. HTTP и REST", "items": [
                    {"title": "RFC 9110 HTTP Semantics", "url": "https://www.rfc-editor.org/rfc/rfc9110.html", "note": "методы, коды"}]},
                  {"title": "3. Spring MVC для REST", "items": [{"section": 70, "note": "глава 3: версионирование"}]},
                  {"title": "8. Клиенты REST", "items": []}]}
                """));

        assertThat(count).isEqualTo(2);
        verify(topics).deleteBlocks(TOPIC);
        verify(topics).insertItem(100L, 0, new TopicItem("RFC 9110 HTTP Semantics", "методы, коды", null,
                "https://www.rfc-editor.org/rfc/rfc9110.html"));
        verify(topics).insertItem(101L, 0, new TopicItem("Pro Spring Boot 4 → Web Development with Spring Boot",
                "глава 3: версионирование", 70L, null));
        verify(topics).insertBlock(TOPIC, 2, "8. Клиенты REST");
    }

    @Test
    void wrongTopicUnknownSectionAndBadItemsAreRefused() {
        assertThatThrownBy(() -> service.load(TOPIC, file("""
                {"topic": "Другая тема", "blocks": [{"title": "A", "items": [
                  {"section": 99}, {"title": "No link"}, {"section": 70, "url": "https://x.io"}, {"url": "https://x.io"}]}]}
                """)))
                .isInstanceOf(TopicException.class)
                .satisfies(error -> assertThat(((TopicException) error).problems()).hasSize(5)
                        .anySatisfy(problem -> assertThat(problem).contains("Другая тема"))
                        .anySatisfy(problem -> assertThat(problem).contains("раздела 99"))
                        .anySatisfy(problem -> assertThat(problem).contains("не оба"))
                        .anySatisfy(problem -> assertThat(problem).contains("нет названия")));
        verify(topics, never()).deleteBlocks(anyLong());
    }

    @Test
    void exportListsCompositionAndLibraryWithSectionNumbers() {
        when(topics.findBlocks(TOPIC)).thenReturn(List.of(new TopicBlock("8. Клиенты REST", List.of())));

        String text = service.export(TOPIC);

        assertThat(text).contains("# Тема: REST API на Spring Boot").contains("### 8. Клиенты REST")
                .contains("Источников нет.").contains("### Pro Spring Boot 4 — Книга · Spring · версия 4")
                .contains("- [70] Web Development with Spring Boot (глава)");
    }

    @Test
    void duplicateTitleIsRefused() {
        when(topics.existsTitle("REST")).thenReturn(true);

        assertThatThrownBy(() -> service.create(" REST ")).isInstanceOf(TopicException.class);
        verify(topics, never()).insert(eq("REST"));
    }
}
