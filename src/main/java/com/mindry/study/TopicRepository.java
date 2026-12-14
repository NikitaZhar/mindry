package com.mindry.study;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Доступ к таблице {@code study_topic} явным SQL через {@link JdbcClient}. */
@Repository
public class TopicRepository {

    private static final String SELECT = "select id, title, goal, deadline from study_topic";

    private final JdbcClient jdbc;

    public TopicRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Все темы, без порядка: порядок задаёт тот, кто их показывает. */
    public List<Topic> findAll() {
        return jdbc.sql(SELECT).query(TopicRepository::mapRow).list();
    }

    /** @return тема или пусто, если такого номера нет */
    public Optional<Topic> findById(long id) {
        return jdbc.sql(SELECT + " where id = :id").param("id", id).query(TopicRepository::mapRow).optional();
    }

    /**
     * @param goal     цель или {@code null}
     * @param deadline срок или {@code null}
     * @return номер новой темы
     */
    public long insert(String title, String goal, LocalDate deadline) {
        return jdbc.sql("insert into study_topic (title, goal, deadline) values (:title, :goal, :deadline) returning id")
                .param("title", title)
                .param("goal", goal)
                .param("deadline", deadline)
                .query(Long.class).single();
    }

    /**
     * @param goal     цель или {@code null}
     * @param deadline срок или {@code null}
     * @return число изменённых строк: 0, если темы нет
     */
    public int update(long id, String title, String goal, LocalDate deadline) {
        return jdbc.sql("update study_topic set title = :title, goal = :goal, deadline = :deadline where id = :id")
                .param("title", title)
                .param("goal", goal)
                .param("deadline", deadline)
                .param("id", id)
                .update();
    }

    /** @return число удалённых строк: 0, если темы нет */
    public int delete(long id) {
        return jdbc.sql("delete from study_topic where id = :id").param("id", id).update();
    }

    private static Topic mapRow(ResultSet row, int rowNumber) throws SQLException {
        return new Topic(row.getLong("id"), row.getString("title"), row.getString("goal"),
                row.getObject("deadline", LocalDate.class));
    }
}
