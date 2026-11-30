package com.mindry.study;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springframework.stereotype.Service;

import com.mindry.text.Markdown;

/**
 * План темы обучения — текст Markdown ({@link PlanFile}): загрузка файла в редактор, сохранение, дерево для страницы.
 */
@Service
public class PlanService {

    /** Знак порядка байтов UTF-8 в начале файла, который ставят некоторые редакторы. */
    private static final String BYTE_ORDER_MARK = "﻿";

    private final PlanRepository repository;

    public PlanService(PlanRepository repository) {
        this.repository = repository;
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
        String plan = PlanFile.clean(text);
        if (plan.isEmpty()) {
            throw new PlanException("В файле не найдено ни одного заголовка плана.");
        }
        return plan;
    }

    /**
     * @return текст плана для редактора; пустой, если план не загружен
     * @throws TopicNotFoundException если темы нет
     */
    public String text(long topicId) {
        return repository.findPlan(topicId).orElseThrow(() -> new TopicNotFoundException(topicId));
    }

    /**
     * Заменяет текст плана; пробелы и пустые строки по краям убираются.
     *
     * @throws TopicNotFoundException если темы нет
     */
    public void save(long topicId, String plan) {
        if (repository.updatePlan(topicId, plan == null ? "" : plan.strip()) == 0) {
            throw new TopicNotFoundException(topicId);
        }
    }

    /**
     * @return дерево плана с HTML текста узлов; пустой план, если не загружен
     * @throws TopicNotFoundException если темы нет
     */
    public Plan plan(long topicId) {
        PlanFile.Outline outline = PlanFile.outline(text(topicId));
        return new Plan(html(outline.leading()), items(outline.sections()));
    }

    private static List<PlanItem> items(List<PlanFile.Section> sections) {
        return sections.stream()
                .map(section -> new PlanItem(section.title(), html(section.markdown()), items(section.children())))
                .toList();
    }

    private static String html(String markdown) {
        return markdown.isEmpty() ? "" : Markdown.toHtml(markdown);
    }
}
