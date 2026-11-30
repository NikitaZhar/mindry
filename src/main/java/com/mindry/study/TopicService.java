package com.mindry.study;

import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

/** Темы обучения: группы по состоянию, создание, изменение, удаление. */
@Service
public class TopicService {

    private final TopicRepository repository;

    public TopicService(TopicRepository repository) {
        this.repository = repository;
    }

    /**
     * Темы, сгруппированные по состоянию.
     *
     * @return группы в порядке {@link TopicState} (только непустые), внутри — по алфавиту названия без учёта регистра;
     *         пустой список, если тем нет
     */
    public List<StateGroup> groupedByState() {
        // EnumMap хранит ключи в порядке объявления констант перечисления — это и есть порядок групп.
        Map<TopicState, List<Topic>> byState = repository.findAll().stream()
                .sorted(Comparator.comparing(Topic::title, String.CASE_INSENSITIVE_ORDER))
                .collect(Collectors.groupingBy(Topic::state, () -> new EnumMap<>(TopicState.class), Collectors.toList()));
        return byState.entrySet().stream()
                .map(group -> new StateGroup(group.getKey(), List.copyOf(group.getValue())))
                .toList();
    }

    /** @throws TopicNotFoundException если темы нет */
    public Topic get(long id) {
        return repository.findById(id).orElseThrow(() -> new TopicNotFoundException(id));
    }

    /**
     * @param form проверенная форма; пробелы по краям названия убираются
     * @return номер новой темы
     */
    public long create(TopicForm form) {
        return repository.insert(form.getTitle().strip(), form.getState());
    }

    /** @throws TopicNotFoundException если темы нет */
    public void update(long id, TopicForm form) {
        if (repository.update(id, form.getTitle().strip(), form.getState()) == 0) {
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
}
