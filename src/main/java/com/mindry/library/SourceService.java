package com.mindry.library;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

/**
 * Правила библиотеки источников: группы по технологии, одно написание технологии, один адрес — один источник.
 */
@Service
public class SourceService {

    /** Номер, которого нет ни у одного источника: при создании исключать из сравнения некого. */
    private static final long NO_SOURCE = 0;

    private static final Comparator<String> ALPHABETICAL = String.CASE_INSENSITIVE_ORDER;

    private final SourceRepository repository;

    public SourceService(SourceRepository repository) {
        this.repository = repository;
    }

    /**
     * Источники, сгруппированные по технологии.
     *
     * @return группы по алфавиту технологии, внутри группы источники по алфавиту названия (без учёта регистра);
     *         пустой список, если библиотека пуста
     */
    public List<TechnologyGroup> groupedByTechnology() {
        List<Source> sorted = new ArrayList<>(repository.findAll());
        sorted.sort(Comparator.comparing((Source source) -> source.card().technology(), ALPHABETICAL)
                .thenComparing(source -> source.card().title(), ALPHABETICAL));
        Map<String, List<Source>> byTechnology = new LinkedHashMap<>();
        for (Source source : sorted) {
            byTechnology.computeIfAbsent(source.card().technology(), technology -> new ArrayList<>()).add(source);
        }
        return byTechnology.entrySet().stream()
                .map(group -> new TechnologyGroup(group.getKey(), List.copyOf(group.getValue())))
                .toList();
    }

    /** @return уже введённые технологии — подсказки поля «Технология» */
    public List<String> technologies() {
        return repository.findTechnologies();
    }

    /**
     * @param id номер источника
     * @return источник
     * @throws SourceNotFoundException если источника нет
     */
    public Source get(long id) {
        return repository.findById(id).orElseThrow(() -> new SourceNotFoundException(id));
    }

    /**
     * Добавляет источник. Поля без текста сохраняются как пустые ({@code null}); технология, которая отличается
     * от уже записанной только регистром, сохраняется в записанном написании — иначе одна технология дала бы две группы.
     *
     * @param form проверенная форма (правила полей — в {@link SourceForm})
     * @return номер нового источника
     * @throws DuplicateAddressException если источник с таким адресом уже есть
     */
    public long create(SourceForm form) {
        try {
            return repository.insert(toCard(form, NO_SOURCE), form.getAddedOn());
        } catch (DuplicateKeyException duplicate) {
            throw new DuplicateAddressException();
        }
    }

    /**
     * Меняет карточку источника по тем же правилам, что {@link #create}; дата добавления не меняется.
     *
     * @throws DuplicateAddressException если адрес уже есть у другого источника
     * @throws SourceNotFoundException   если источника нет
     */
    public void update(long id, SourceForm form) {
        int changed;
        try {
            changed = repository.update(id, toCard(form, id));
        } catch (DuplicateKeyException duplicate) {
            throw new DuplicateAddressException();
        }
        if (changed == 0) {
            throw new SourceNotFoundException(id);
        }
    }

    /**
     * Удаляет источник безвозвратно.
     *
     * @throws SourceNotFoundException если источника нет
     */
    public void delete(long id) {
        if (repository.delete(id) == 0) {
            throw new SourceNotFoundException(id);
        }
    }

    private SourceCard toCard(SourceForm form, long sourceId) {
        String technology = form.getTechnology().strip();
        String recorded = repository.findTechnologyIgnoreCase(technology, sourceId).orElse(technology);
        return new SourceCard(form.getTitle().strip(), form.getKind(), recorded,
                blankToNull(form.getProductVersion()), blankToNull(form.getAddress()));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
