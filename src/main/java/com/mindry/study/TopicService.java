package com.mindry.study;

import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Service;

/** Темы обучения: список, создание, изменение, удаление (технический проект §3б, п. 1). */
@Service
public class TopicService {

    private final TopicRepository repository;

    public TopicService(TopicRepository repository) {
        this.repository = repository;
    }

    /** @return все темы по алфавиту названия без учёта регистра; пустой список, если тем нет */
    public List<Topic> list() {
        return repository.findAll().stream()
                .sorted(Comparator.comparing(Topic::title, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /** @throws TopicNotFoundException если темы нет */
    public Topic get(long id) {
        return repository.findById(id).orElseThrow(() -> new TopicNotFoundException(id));
    }

    /**
     * @param form проверенная форма; пробелы по краям названия и цели убираются, пустая цель — не указана
     * @return номер новой темы
     */
    public long create(TopicForm form) {
        return repository.insert(form.getTitle().strip(), goal(form), form.getDeadline());
    }

    /**
     * @param form проверенная форма — как у {@link #create}
     * @throws TopicNotFoundException если темы нет
     */
    public void update(long id, TopicForm form) {
        if (repository.update(id, form.getTitle().strip(), goal(form), form.getDeadline()) == 0) {
            throw new TopicNotFoundException(id);
        }
    }

    /**
     * Удаляет тему безвозвратно.
     *
     * @throws TopicNotFoundException если темы нет
     */
    public void delete(long id) {
        if (repository.delete(id) == 0) {
            throw new TopicNotFoundException(id);
        }
    }

    /** @return цель без пробелов по краям; пустая или из одних пробелов — {@code null} (не указана) */
    private static String goal(TopicForm form) {
        String goal = form.getGoal();
        return goal == null || goal.isBlank() ? null : goal.strip();
    }
}
