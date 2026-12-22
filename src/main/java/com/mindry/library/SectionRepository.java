package com.mindry.library;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Доступ к таблице {@code lib_section} явным SQL. Тексты разделов ({@code content}, {@code markdown}) читаются только
 * {@link #findContent} и {@link #findTexts}, чтобы оглавление не тянуло тексты всех страниц.
 */
@Repository
public class SectionRepository {

    private static final String SELECT = """
            select id, source_id, parent_id, ord, kind, title, address, summary, page, quiz
            from lib_section""";

    private final JdbcClient jdbc;

    public SectionRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** @return все разделы источника, без текста unit */
    public List<Section> findBySource(long sourceId) {
        return jdbc.sql(SELECT + " where source_id = :sourceId").param("sourceId", sourceId)
                .query(SectionRepository::mapRow).list();
    }

    public Optional<Section> findById(long id) {
        return jdbc.sql(SELECT + " where id = :id").param("id", id).query(SectionRepository::mapRow).optional();
    }

    /** @return все разделы источника с этим адресом — один модуль может стоять в нескольких learning paths */
    public List<Section> findByAddress(long sourceId, String address) {
        return jdbc.sql(SELECT + " where source_id = :sourceId and address = :address order by id")
                .param("sourceId", sourceId).param("address", address)
                .query(SectionRepository::mapRow).list();
    }

    /** @return раздел с этим адресом у этого родителя ({@code null} — верхний уровень) или пусто */
    public Optional<Section> findAt(long sourceId, Long parentId, String address) {
        String parentCondition = parentId == null ? "parent_id is null" : "parent_id = :parentId";
        JdbcClient.StatementSpec statement = jdbc.sql(
                        SELECT + " where source_id = :sourceId and address = :address and " + parentCondition)
                .param("sourceId", sourceId).param("address", address);
        if (parentId != null) {
            statement = statement.param("parentId", parentId);
        }
        return statement.query(SectionRepository::mapRow).optional();
    }

    /**
     * Тексты нескольких разделов одним запросом — там, где нужны тексты всех узлов поддерева (страница узла с
     * заголовками внутри, окно «Изменить», текст блока вопросов).
     *
     * @return номер раздела → его Markdown и HTML; раздела без того и другого в ответе нет
     */
    public Map<Long, SectionText> findTexts(Collection<Long> ids) {
        Map<Long, SectionText> texts = new HashMap<>();
        if (ids.isEmpty()) {
            return texts;
        }
        jdbc.sql("select id, markdown, content from lib_section where id in (:ids) and (markdown is not null or content is not null)")
                .param("ids", ids)
                .query((ResultSet row) -> {
                    texts.put(row.getLong(1), new SectionText(row.getString(2), row.getString(3)));
                });
        return texts;
    }

    /**
     * Пометки «проверить» в текстах разделов источника — подсчёт в базе, без чтения самих текстов (строка «Не проверено
     * мест», §161, §189): число вхождений — разница длины текста с пометками и без них, делённая на длину пометки.
     *
     * @param sourceId источник
     * @param mark     начало пометки ({@code <!-- проверить: })
     * @return номер раздела → число пометок в его Markdown; раздела без пометок (и без Markdown) в ответе нет
     */
    public Map<Long, Integer> countMarks(long sourceId, String mark) {
        Map<Long, Integer> counts = new HashMap<>();
        jdbc.sql("""
                select id, (length(markdown) - length(replace(markdown, :mark, ''))) / length(:mark)
                from lib_section where source_id = :sourceId and strpos(markdown, :mark) > 0""")
                .param("sourceId", sourceId).param("mark", mark)
                .query((ResultSet row) -> {
                    counts.put(row.getLong(1), row.getInt(2));
                });
        return counts;
    }

    /**
     * Текст раздела.
     *
     * @param markdown исходный Markdown или {@code null} (текст с сайта — только HTML)
     * @param content  очищенный HTML или {@code null}
     */
    public record SectionText(String markdown, String content) {
    }

    /** @return текст unit или пусто, если текста нет */
    public Optional<String> findContent(long id) {
        return jdbc.sql("select content from lib_section where id = :id and content is not null").param("id", id)
                .query(String.class).optional();
    }

    /** @return следующий свободный порядок среди разделов этого родителя ({@code null} — верхний уровень) */
    public int nextOrd(long sourceId, Long parentId) {
        String parentCondition = parentId == null ? "parent_id is null" : "parent_id = :parentId";
        JdbcClient.StatementSpec statement = jdbc.sql(
                        "select coalesce(max(ord) + 1, 0) from lib_section where source_id = :sourceId and " + parentCondition)
                .param("sourceId", sourceId);
        if (parentId != null) {
            statement = statement.param("parentId", parentId);
        }
        return statement.query(Integer.class).single();
    }

    /** Удаляет раздел вместе с вложенными разделами и рисунками ({@code on delete cascade}). */
    public void delete(long id) {
        jdbc.sql("delete from lib_section where id = :id").param("id", id).update();
    }

    /**
     * @param content текст unit или {@code null}
     * @return номер нового раздела
     */
    public long insert(SectionPosition position, SectionHeading heading, SectionNotes notes, String content) {
        return jdbc.sql("""
                        insert into lib_section (source_id, parent_id, ord, kind, title, address, summary, content)
                        values (:sourceId, :parentId, :ord, :kind, :title, :address, :summary, :content)
                        returning id""")
                .param("sourceId", position.sourceId())
                .param("parentId", position.parentId())
                .param("ord", position.ord())
                .param("kind", heading.kind().name())
                .param("title", heading.title())
                .param("address", heading.address())
                .param("summary", notes.summary())
                .param("content", content)
                .query(Long.class).single();
    }

    /** Меняет название, Markdown и HTML раздела из фрагмента. */
    public void updateText(long id, String title, String markdown, String content) {
        jdbc.sql("update lib_section set title = :title, markdown = :markdown, content = :content where id = :id")
                .param("title", title).param("markdown", markdown).param("content", content).param("id", id).update();
    }

    /** Узел — заголовок внутри текста узла над ним, а не отдельная страница ({@link Section#page}). */
    public void markInline(long id) {
        jdbc.sql("update lib_section set page = false where id = :id").param("id", id).update();
    }

    /**
     * Обновляет узел при повторной загрузке: название, место среди детей родителя, отдельный узел или заголовок
     * внутри текста, Markdown и HTML. Номер, вид, адрес, флажок «Вопросы» и ссылки на узел сохраняются; адрес меняет
     * {@link #updateAddress}.
     */
    public void updateNode(long id, String title, int ord, boolean page, SectionText text) {
        jdbc.sql("""
                        update lib_section set title = :title, ord = :ord, page = :page, markdown = :markdown,
                               content = :content
                        where id = :id""")
                .param("title", title).param("ord", ord).param("page", page).param("markdown", text.markdown())
                .param("content", text.content()).param("id", id).update();
    }

    /** Переносит раздел со всем, что под ним, к другому родителю (заголовок внутри текста — под другой заголовок, §224). */
    public void updateParent(long id, long parentId) {
        jdbc.sql("update lib_section set parent_id = :parentId where id = :id").param("parentId", parentId).param("id", id).update();
    }

    /** Меняет место раздела среди разделов того же родителя (§207). */
    public void updateOrd(long id, int ord) {
        jdbc.sql("update lib_section set ord = :ord where id = :id").param("ord", ord).param("id", id).update();
    }

    /** Меняет адрес раздела (раздел текста при повторной загрузке получает адрес из пометки в тексте). */
    public void updateAddress(long id, String address) {
        jdbc.sql("update lib_section set address = :address where id = :id").param("address", address).param("id", id).update();
    }

    /** @return номер раздела → название его источника; раздела, которого в библиотеке нет, нет и в ответе */
    public Map<Long, String> books(Collection<Long> ids) {
        Map<Long, String> books = new HashMap<>();
        jdbc.sql("""
                        select section.id, source.title from lib_section section
                        join lib_source source on source.id = section.source_id
                        where section.id in (:ids)""")
                .param("ids", ids)
                .query((ResultSet row) -> {
                    books.put(row.getLong(1), row.getString(2));
                });
        return books;
    }

    /** @return ключевые понятия узла (§238) — текст из базы, термин в строке; пусто — списка нет */
    public Optional<String> findConcepts(long id) {
        return jdbc.sql("select concepts from lib_section where id = :id and concepts is not null").param("id", id)
                .query(String.class).optional();
    }

    /** Записывает ключевые понятия узла (§238); {@code null} — списка нет. */
    public void updateConcepts(long id, String concepts) {
        jdbc.sql("update lib_section set concepts = :concepts where id = :id")
                .param("concepts", concepts).param("id", id).update();
    }

    /** @return из номеров — разделы, у которых есть ключевые понятия (§238); список номеров не пуст */
    public Set<Long> withConcepts(Collection<Long> ids) {
        return Set.copyOf(jdbc.sql("select id from lib_section where id in (:ids) and concepts is not null")
                .param("ids", ids).query(Long.class).list());
    }

    /** Узел — отдельный: своя страница ({@link Section#page}). */
    public void markPage(long id) {
        jdbc.sql("update lib_section set page = true where id = :id").param("id", id).update();
    }

    /** Узел — снова заголовок внутри текста узла выше: без своей страницы ({@link Section#page}, §160). */
    public void unmarkPage(long id) {
        jdbc.sql("update lib_section set page = false where id = :id").param("id", id).update();
    }

    /** Ставит или снимает флажок «Вопросы» ({@link Section#quiz}). */
    public void updateQuiz(long id, boolean quiz) {
        jdbc.sql("update lib_section set quiz = :quiz where id = :id").param("quiz", quiz).param("id", id).update();
    }

    /** Исходный Markdown раздела текста — для правки. */
    public void updateMarkdown(long id, String markdown) {
        jdbc.sql("update lib_section set markdown = :markdown where id = :id")
                .param("markdown", markdown).param("id", id).update();
    }

    public void updateContent(long id, String content) {
        jdbc.sql("update lib_section set content = :content where id = :id")
                .param("content", content).param("id", id).update();
    }

    private static Section mapRow(ResultSet row, int rowNumber) throws SQLException {
        SectionPosition position = new SectionPosition(row.getLong("source_id"),
                row.getObject("parent_id", Long.class), row.getInt("ord"));
        SectionHeading heading = new SectionHeading(SectionKind.valueOf(row.getString("kind")),
                row.getString("title"), row.getString("address"));
        SectionNotes notes = new SectionNotes(row.getString("summary"));
        return new Section(row.getLong("id"), position, heading, notes,
                new Section.Flags(row.getBoolean("page"), row.getBoolean("quiz")));
    }
}
