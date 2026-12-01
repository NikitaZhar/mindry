package com.mindry.study;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springframework.stereotype.Service;

import com.mindry.library.OutlineNode;
import com.mindry.library.SectionService;
import com.mindry.library.Source;
import com.mindry.text.Markdown;

/**
 * План темы обучения — текст Markdown (загрузка файла — {@link PlanImport}, разбор текста — {@link PlanText}): загрузка файла в редактор, сохранение, дерево для страницы.
 */
@Service
public class PlanService {

    /** Знак порядка байтов UTF-8 в начале файла, который ставят некоторые редакторы. */
    private static final String BYTE_ORDER_MARK = "﻿";

    private final PlanRepository repository;
    private final SectionService sections;

    public PlanService(PlanRepository repository, SectionService sections) {
        this.repository = repository;
        this.sections = sections;
    }

    /**
     * Оглавление источника библиотеки для окна «Вставить из библиотеки»: у каждого раздела — строка плана со
     * ссылкой на него.
     *
     * @param source источник библиотеки
     * @return разделы верхнего уровня с вложенными; пусто, если оглавление не загружено
     */
    public List<LibraryChoice> libraryChoices(Source source) {
        return choices(sections.outline(source.id()), source.card().title());
    }

    private static List<LibraryChoice> choices(List<OutlineNode> nodes, String source) {
        return nodes.stream()
                .map(node -> new LibraryChoice(node.section().heading().title(),
                        PlanText.libraryLine(node.section().heading().title(), node.section().id(), source),
                        choices(node.children(), source)))
                .toList();
    }

    /**
     * Файл учебного плана → чистый текст плана для редактора; ничего не сохраняет.
     *
     * @param file содержимое файла {@code .md} в UTF-8
     * @return текст плана: заголовки узлов и материалы
     * @throws PlanException если в плане файла нет ни одного заголовка
     */
    public String fromFile(byte[] file) {
        String text = new String(file, StandardCharsets.UTF_8);
        if (text.startsWith(BYTE_ORDER_MARK)) {
            text = text.substring(1);
        }
        String plan = PlanImport.clean(text);
        if (plan.isEmpty()) {
            throw new PlanException("В файле не найдено ни одного заголовка плана.");
        }
        return plan;
    }

    /**
     * @param topicId номер темы
     * @return текст плана для редактора; пустой, если план не загружен
     * @throws TopicNotFoundException если темы нет
     */
    public String text(long topicId) {
        return repository.findPlan(topicId).orElseThrow(() -> new TopicNotFoundException(topicId));
    }

    /**
     * Заменяет текст плана; пробелы и пустые строки по краям убираются.
     *
     * @param topicId номер темы
     * @param plan    текст из редактора; {@code null} — пустой план
     * @throws TopicNotFoundException если темы нет
     */
    public void save(long topicId, String plan) {
        if (repository.updatePlan(topicId, plan == null ? "" : plan.strip()) == 0) {
            throw new TopicNotFoundException(topicId);
        }
    }

    /**
     * Дерево плана для страницы. Ссылка на удалённый раздел библиотеки — названием без ссылки с пометкой «раздел
     * удалён» ({@link PlanText#withDeletedMarked}).
     *
     * @param topicId номер темы — для пометки ссылок на разделы библиотеки ({@link PlanText#withPlanContext})
     * @param text    сохранённый текст плана ({@link #text})
     * @return дерево с HTML текста узлов; пустой план, если текст пуст
     */
    public Plan plan(long topicId, String text) {
        PlanText.Outline outline = PlanText.outline(text);
        java.util.Set<Long> linked = PlanText.sectionIds(text);
        java.util.Set<Long> existing = linked.isEmpty() ? java.util.Set.of() : sections.existing(linked);
        return new Plan(html(outline.leading(), topicId, existing), items(outline.sections(), topicId, existing));
    }

    private static List<PlanItem> items(List<PlanText.Section> sections, long topicId, java.util.Set<Long> existing) {
        return sections.stream()
                .map(section -> new PlanItem(section.title(), html(section.markdown(), topicId, existing),
                        items(section.children(), topicId, existing)))
                .toList();
    }

    /** @return HTML текста; ссылки на разделы библиотеки — с пометкой плана ({@link PlanText#withPlanContext}) */
    private static String html(String markdown, long topicId, java.util.Set<Long> existing) {
        return markdown.isEmpty() ? ""
                : Markdown.toHtml(PlanText.withPlanContext(PlanText.withDeletedMarked(markdown, existing), topicId));
    }
}
