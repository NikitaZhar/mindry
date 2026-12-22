package com.mindry.study;

import java.util.List;
import java.util.Objects;

import com.mindry.quiz.BlockState;

/**
 * План темы для страницы (технический проект §3б, п. 7; §213): слева — два верхних уровня заголовков свёрнутым списком,
 * справа — содержимое выбранного: блоки теории по подразделам.
 *
 * @param leadingHtml очищенный HTML текста до первого заголовка, может быть пустым
 * @param items       верхний уровень по порядку
 */
public record Plan(String leadingHtml, List<Item> items) {

    /** @return план не загружен или пуст */
    public boolean isEmpty() {
        return leadingHtml.isEmpty() && items.isEmpty();
    }

    /**
     * Строка списка слева: верхний уровень или уровень под ним.
     *
     * @param number   номер строки на странице, с 1, — по нему открывается содержимое справа
     * @param title    название
     * @param repeat   есть вопросы, которые отвечали и пора повторить, — у блоков под ним
     * @param sections содержимое справа; пусто — показывать нечего (группа без своего текста)
     * @param children уровень под ним; у второго уровня — пусто
     */
    public record Item(int number, String title, boolean repeat, List<Section> sections, List<Item> children) {

        /**
         * @return у пункта ровно один блок теории, и название блока — название пункта: в списке главы (§240) пункт —
         *         строкой этого блока, без своего заголовка
         */
        public boolean namedByBlock() {
            List<Block> blocks = sections.stream().flatMap(section -> section.parts().stream()).map(Part::block)
                    .filter(Objects::nonNull).toList();
            return blocks.size() == 1 && blocks.getFirst().link().title().equals(title);
        }
    }

    /**
     * Подраздел справа.
     *
     * @param title название; {@code null} — содержимое прямо под самим пунктом
     * @param parts текст и блоки теории по порядку; пусто — теории нет
     */
    public record Section(String title, List<Part> parts) {
    }

    /**
     * Кусок подраздела: или текст, или блок теории.
     *
     * @param html  очищенный HTML текста; {@code null} — это блок
     * @param block блок теории; {@code null} — это текст
     */
    public record Part(String html, Block block) {
    }

    /**
     * Блок теории — раздел библиотеки, на который ссылается план; вопросы — этого раздела (решение владельца 15.12, §213).
     *
     * @param link  ссылка в тексте плана: раздел, название, примечание
     * @param book  книга раздела; {@code null} — раздел удалён
     * @param label текст после названия ({@link PlanText#label}); может быть пустым
     * @param quiz     его вопросы на сегодня
     * @param prepared у раздела есть ключевые понятия (§238); нет — в строке «Подготовить»: текст раздела для их подготовки
     */
    public record Block(PlanText.Link link, String book, String label, BlockState quiz, boolean prepared) {

        /** @return раздел в библиотеке есть; нет — удалён */
        public boolean exists() {
            return book != null;
        }
    }
}
