package com.mindry.library;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Доступ к таблице {@code lib_source} явным SQL через {@link JdbcClient}.
 * Повтор адреса отклоняет ограничение {@code unique} базы: {@link #insert} и {@link #update}
 * бросают {@link org.springframework.dao.DuplicateKeyException}.
 */
@Repository
public class SourceRepository {

    private static final String SELECT = """
            select id, title, kind, technology, product_version, address, added_on
            from lib_source""";

    private final JdbcClient jdbc;

    public SourceRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Все источники, без порядка: порядок задаёт тот, кто их показывает. */
    public List<Source> findAll() {
        return jdbc.sql(SELECT).query(SourceRepository::mapRow).list();
    }

    /**
     * @param id номер источника
     * @return источник или пусто, если такого номера нет
     */
    public Optional<Source> findById(long id) {
        return jdbc.sql(SELECT + " where id = :id").param("id", id).query(SourceRepository::mapRow).optional();
    }

    /** Все различные технологии, по алфавиту без учёта регистра, — подсказки поля «Технология». */
    public List<String> findTechnologies() {
        return jdbc.sql("select technology from lib_source group by technology order by lower(technology)")
                .query(String.class).list();
    }

    /**
     * Технология, уже записанная у другого источника, которая отличается от данной только регистром.
     *
     * @param technology технология из формы
     * @param excludedId источник, который не учитывается (тот, что сейчас меняется); 0 — никакой
     * @return записанное написание или пусто
     */
    public Optional<String> findTechnologyIgnoreCase(String technology, long excludedId) {
        return jdbc.sql("""
                        select technology from lib_source
                        where lower(technology) = lower(:technology) and id <> :excludedId
                        limit 1""")
                .param("technology", technology)
                .param("excludedId", excludedId)
                .query(String.class).optional();
    }

    /**
     * @param card    карточка нового источника
     * @param addedOn дата добавления
     * @return номер нового источника
     */
    public long insert(SourceCard card, LocalDate addedOn) {
        return jdbc.sql("""
                        insert into lib_source (title, kind, technology, product_version, address, added_on)
                        values (:title, :kind, :technology, :productVersion, :address, :addedOn)
                        returning id""")
                .params(cardParams(card))
                .param("addedOn", addedOn)
                .query(Long.class).single();
    }

    /**
     * Меняет карточку; дата добавления не меняется.
     *
     * @return число изменённых строк: 0, если источника нет
     */
    public int update(long id, SourceCard card) {
        return jdbc.sql("""
                        update lib_source
                        set title = :title, kind = :kind, technology = :technology,
                            product_version = :productVersion, address = :address
                        where id = :id""")
                .params(cardParams(card))
                .param("id", id)
                .update();
    }

    /** @return число удалённых строк: 0, если источника нет */
    public int delete(long id) {
        return jdbc.sql("delete from lib_source where id = :id").param("id", id).update();
    }

    /** Параметры карточки; {@link HashMap}, потому что пустые поля передаются как {@code null}. */
    private static Map<String, Object> cardParams(SourceCard card) {
        Map<String, Object> params = new HashMap<>();
        params.put("title", card.title());
        params.put("kind", card.kind().name());
        params.put("technology", card.technology());
        params.put("productVersion", card.productVersion());
        params.put("address", card.address());
        return params;
    }

    private static Source mapRow(ResultSet row, int rowNumber) throws SQLException {
        SourceCard card = new SourceCard(row.getString("title"), SourceKind.valueOf(row.getString("kind")),
                row.getString("technology"), row.getString("product_version"), row.getString("address"));
        return new Source(row.getLong("id"), card, row.getObject("added_on", LocalDate.class));
    }
}
