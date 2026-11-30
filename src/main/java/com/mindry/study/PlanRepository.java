package com.mindry.study;

import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Текст плана темы — столбец {@code study_topic.plan} — явным SQL через {@link JdbcClient}. */
@Repository
public class PlanRepository {

    private final JdbcClient jdbc;

    public PlanRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** @return текст плана (пустой, если план не загружен) или пусто, если темы нет */
    public Optional<String> findPlan(long topicId) {
        return jdbc.sql("select plan from study_topic where id = :id").param("id", topicId).query(String.class).optional();
    }

    /** @return число изменённых строк: 0, если темы нет */
    public int updatePlan(long topicId, String plan) {
        return jdbc.sql("update study_topic set plan = :plan where id = :id")
                .param("plan", plan)
                .param("id", topicId)
                .update();
    }
}
