package com.mindry.topic;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mindry.library.PageEntry;
import com.mindry.library.Section;
import com.mindry.library.SectionNotFoundException;
import com.mindry.library.SectionService;
import com.mindry.library.Source;
import com.mindry.library.SourceService;
import com.mindry.library.TechnologyGroup;

/**
 * Темы: создание, страница темы, выгрузка состава для подготовки в чате и загрузка состава из файла.
 */
@Service
public class TopicService {

    /** Разделитель «источник → раздел» в названии пункта из библиотеки. */
    static final String PATH = " → ";

    private final TopicRepository topics;
    private final SectionService sections;
    private final SourceService sources;
    private final ObjectMapper json;
    private final TransactionTemplate transactions;

    public TopicService(TopicRepository topics, SectionService sections, SourceService sources, ObjectMapper json,
                        TransactionTemplate transactions) {
        this.topics = topics;
        this.sections = sections;
        this.sources = sources;
        this.json = json;
        this.transactions = transactions;
    }

    public List<Topic> list() {
        return topics.findAll();
    }

    /**
     * @return номер новой темы
     * @throws TopicException если название пусто или такая тема уже есть
     */
    public long create(String title) {
        String name = title == null ? "" : title.strip();
        if (name.isEmpty()) {
            throw new TopicException(List.of("Введите название темы"));
        }
        if (topics.existsTitle(name)) {
            throw new TopicException(List.of("Тема «" + name + "» уже есть"));
        }
        return topics.insert(name);
    }

    /** @throws TopicNotFoundException если темы нет */
    public Topic get(long id) {
        return topics.findById(id).orElseThrow(() -> new TopicNotFoundException(id));
    }

    /** @return блоки темы с источниками */
    public List<TopicBlock> blocks(long id) {
        get(id);
        return topics.findBlocks(id);
    }

    public void delete(long id) {
        get(id);
        topics.delete(id);
    }

    /**
     * Выгрузка для подготовки состава в чате: тема, её текущий состав и оглавление всей библиотеки — источники и их
     * подтемы, главы и разделы с номерами, на которые ссылается файл состава.
     */
    public String export(long id) {
        Topic topic = get(id);
        StringBuilder text = new StringBuilder("# Тема: ").append(topic.title()).append("\n\n")
                .append("Состав темы для проверки. Ответ — файл `.json` по правилам `docs/topic-rules.md`.\n\n")
                .append("## Текущий состав\n\n");
        List<TopicBlock> blocks = topics.findBlocks(id);
        if (blocks.isEmpty()) {
            text.append("Пока пусто.\n\n");
        }
        for (TopicBlock block : blocks) {
            text.append("### ").append(block.title()).append("\n\n");
            if (block.items().isEmpty()) {
                text.append("Источников нет.\n");
            }
            for (TopicItem item : block.items()) {
                text.append("- ").append(item.inLibrary() ? "[" + item.sectionId() + "] " : "[внешний] ")
                        .append(item.title());
                if (item.url() != null) {
                    text.append(" — ").append(item.url());
                }
                if (item.note() != null) {
                    text.append(" — ").append(item.note());
                }
                text.append('\n');
            }
            text.append('\n');
        }
        text.append("## Библиотека\n\nНомер в квадратных скобках — `section` в файле состава.\n\n");
        for (TechnologyGroup group : sources.groupedByTechnology()) {
            for (Source source : group.sources()) {
                text.append("### ").append(source.card().title()).append(" — ").append(source.card().kind().getLabel())
                        .append(" · ").append(group.technology());
                if (source.card().productVersion() != null && !source.card().productVersion().isBlank()) {
                    text.append(" · версия ").append(source.card().productVersion());
                }
                if (source.card().address() != null && !source.card().address().isBlank()) {
                    text.append(" · ").append(source.card().address());
                }
                text.append("\n\n");
                for (PageEntry entry : sections.pageOutline(source.id())) {
                    text.append("  ".repeat(entry.depth())).append("- [").append(entry.section().id()).append("] ")
                            .append(entry.section().heading().title()).append(" (").append(roleName(entry)).append(")\n");
                }
                text.append('\n');
            }
        }
        return text.toString().strip() + "\n";
    }

    private static String roleName(PageEntry entry) {
        return switch (entry.role()) {
            case SUBTOPIC -> "подтема";
            case CHAPTER -> "глава";
            default -> "раздел";
        };
    }

    /**
     * Загружает состав темы из файла: прежний состав заменяется целиком. Файл проверяется до сохранения.
     *
     * @return число источников
     * @throws TopicException со списком нарушений
     */
    public int load(long id, byte[] file) {
        Topic topic = get(id);
        TopicFile composition;
        try {
            composition = json.readValue(file, TopicFile.class);
        } catch (IOException unreadable) {
            throw new TopicException(List.of("Файл не читается как JSON состава темы: " + unreadable.getMessage()));
        }
        List<String> problems = new ArrayList<>();
        if (!normal(composition.topic()).equals(normal(topic.title()))) {
            problems.add("Файл для темы «" + composition.topic() + "», а загружается в «" + topic.title() + "».");
        }
        List<TopicBlock> blocks = resolve(composition, problems);
        if (!problems.isEmpty()) {
            throw new TopicException(problems);
        }
        transactions.executeWithoutResult(status -> {
            topics.deleteBlocks(id);
            for (int ord = 0; ord < blocks.size(); ord++) {
                TopicBlock block = blocks.get(ord);
                long blockId = topics.insertBlock(id, ord, block.title());
                for (int item = 0; item < block.items().size(); item++) {
                    topics.insertItem(blockId, item, block.items().get(item));
                }
            }
        });
        return blocks.stream().mapToInt(block -> block.items().size()).sum();
    }

    /** Блоки файла → блоки темы: у раздела библиотеки — название «источник → раздел»; нарушения — в список. */
    private List<TopicBlock> resolve(TopicFile composition, List<String> problems) {
        List<TopicBlock> blocks = new ArrayList<>();
        if (composition.blocks() == null || composition.blocks().isEmpty()) {
            problems.add("В файле нет блоков.");
            return blocks;
        }
        for (int number = 0; number < composition.blocks().size(); number++) {
            TopicFile.Block block = composition.blocks().get(number);
            String label = "Блок " + (number + 1);
            if (blank(block.title())) {
                problems.add(label + ": нет названия.");
                continue;
            }
            label = "Блок «" + block.title().strip() + "»";
            List<TopicItem> items = new ArrayList<>();
            List<TopicFile.Item> fileItems = block.items() == null ? List.of() : block.items();
            for (int index = 0; index < fileItems.size(); index++) {
                TopicItem item = item(fileItems.get(index), label + ", источник " + (index + 1), problems);
                if (item != null) {
                    items.add(item);
                }
            }
            blocks.add(new TopicBlock(block.title().strip(), List.copyOf(items)));
        }
        return blocks;
    }

    private TopicItem item(TopicFile.Item item, String label, List<String> problems) {
        String note = blank(item.note()) ? null : item.note().strip();
        if (item.section() != null) {
            if (!blank(item.url())) {
                problems.add(label + ": либо раздел библиотеки (section), либо внешняя ссылка (url), не оба.");
                return null;
            }
            try {
                Section section = sections.section(item.section());
                String source = sources.get(section.position().sourceId()).card().title();
                return new TopicItem(source + PATH + section.heading().title(), note, section.id(), null);
            } catch (SectionNotFoundException missing) {
                problems.add(label + ": раздела " + item.section() + " в библиотеке нет.");
                return null;
            }
        }
        String url = blank(item.url()) ? "" : item.url().strip();
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            problems.add(label + ": нужен раздел библиотеки (section) или адрес http(s) (url).");
            return null;
        }
        if (blank(item.title())) {
            problems.add(label + ": у внешнего источника нет названия (title).");
            return null;
        }
        return new TopicItem(item.title().strip(), note, null, url);
    }

    private static boolean blank(String text) {
        return text == null || text.isBlank();
    }

    private static String normal(String text) {
        return text == null ? "" : text.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
}
