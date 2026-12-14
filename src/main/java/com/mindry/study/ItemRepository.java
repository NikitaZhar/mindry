package com.mindry.study;

import java.util.Collection;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Пункты плана — таблица {@code study_item} — явным SQL через {@link JdbcClient}. */
@Repository
public class ItemRepository {

    /**
     * Сохранённый пункт плана.
     *
     * @param id    постоянный номер
     * @param title название — заголовок без разметки
     */
    public record StoredItem(long id, String title) {
    }

    private final JdbcClient jdbc;

    public ItemRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** @return пункты темы в порядке плана; пусто, если их нет */
    public List<StoredItem> list(long topicId) {
        return jdbc.sql("select id, title from study_item where topic_id = :topicId order by ord")
                .param("topicId", topicId)
                .query((row, rowNumber) -> new StoredItem(row.getLong("id"), row.getString("title"))).list();
    }

    /**
     * @param ord место среди пунктов плана, с 0
     * @return номер нового пункта темы
     * @throws org.springframework.dao.DataIntegrityViolationException если темы нет (внешний ключ)
     */
    public long insert(long topicId, int ord, String title) {
        return jdbc.sql("insert into study_item (topic_id, ord, title) values (:topicId, :ord, :title) returning id")
                .param("topicId", topicId).param("ord", ord).param("title", title)
                .query(Long.class).single();
    }

    /** Новое место и название пункта (переставлен, переименован); номер остаётся. */
    public void update(long id, int ord, String title) {
        jdbc.sql("update study_item set ord = :ord, title = :title where id = :id")
                .param("ord", ord).param("title", title).param("id", id).update();
    }

    /**
     * Удаляет пункты темы с этими номерами; номера чужой темы не трогаются.
     *
     * @param ids номера, не пусто ({@code in ()} без значений — ошибка SQL)
     */
    public void delete(long topicId, Collection<Long> ids) {
        jdbc.sql("delete from study_item where topic_id = :topicId and id in (:ids)")
                .param("topicId", topicId).param("ids", ids).update();
    }
}
