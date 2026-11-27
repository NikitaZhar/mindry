package com.mindry.quiz;

import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Доступ к таблице {@code quiz_question} явным SQL. Варианты передаются одной строкой через перевод строки,
 * номера верных — через запятую; база режет их в массивы.
 */
@Repository
public class QuizRepository {

    private static final String SELECT = """
            select id, chapter_id, section_title, question, array_to_string(options, E'\\n') as options,
                   array_to_string(answer, ',') as answer, explanation, comment, box, next_review
            from quiz_question""";
    private static final String OPTION_SEPARATOR = "\n";

    private final JdbcClient jdbc;

    public QuizRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** @return вопросы главы по порядку файла */
    public List<QuizQuestion> findByChapter(long chapterId) {
        return jdbc.sql(SELECT + " where chapter_id = :chapterId order by ord").param("chapterId", chapterId)
                .query(QuizRepository::mapRow).list();
    }

    public Optional<QuizQuestion> findById(long id) {
        return jdbc.sql(SELECT + " where id = :id").param("id", id).query(QuizRepository::mapRow).optional();
    }

    /**
     * Добавляет вопрос или, если в главе уже есть вопрос с этим текстом, обновляет его содержание —
     * коробка, дата показа и комментарий остаются.
     */
    public void save(long chapterId, int ord, QuizFile.Item item) {
        jdbc.sql("""
                        insert into quiz_question (chapter_id, ord, section_title, question, options, answer, explanation)
                        values (:chapterId, :ord, :section, :question, string_to_array(:options, E'\\n'),
                                string_to_array(:answer, ',')::integer[], :explanation)
                        on conflict (chapter_id, question) do update
                        set ord = excluded.ord, section_title = excluded.section_title, options = excluded.options,
                            answer = excluded.answer, explanation = excluded.explanation""")
                .param("chapterId", chapterId)
                .param("ord", ord)
                .param("section", item.section().strip())
                .param("question", item.question().strip())
                .param("options", item.options().stream().map(String::strip).collect(Collectors.joining(OPTION_SEPARATOR)))
                .param("answer", item.answer().stream().map(String::valueOf).collect(Collectors.joining(",")))
                .param("explanation", item.explanation().strip())
                .update();
    }

    /** Удаляет вопросы главы, которых нет среди этих текстов. */
    public void deleteOthers(long chapterId, List<String> questions) {
        jdbc.sql("delete from quiz_question where chapter_id = :chapterId and not (question = any(string_to_array(:questions, E'\\n')))")
                .param("chapterId", chapterId)
                .param("questions", String.join(OPTION_SEPARATOR, questions))
                .update();
    }

    /** Записывает ответ: новая коробка и дата следующего показа. */
    public void updateReview(long id, int box, LocalDate nextReview) {
        jdbc.sql("update quiz_question set box = :box, next_review = :nextReview, answered_at = now() where id = :id")
                .param("box", box).param("nextReview", Date.valueOf(nextReview)).param("id", id).update();
    }

    /** @param comment комментарий; пустой — удаляется */
    public void updateComment(long id, String comment) {
        jdbc.sql("update quiz_question set comment = :comment where id = :id")
                .param("comment", comment == null || comment.isBlank() ? null : comment.strip()).param("id", id).update();
    }

    /** @return сколько вопросов пора повторить, по главам источника; главы без таких вопросов не попадают */
    public Map<Long, Integer> dueByChapter(long sourceId, LocalDate today) {
        Map<Long, Integer> due = new HashMap<>();
        jdbc.sql("""
                        select q.chapter_id, count(*) from quiz_question q join lib_section s on s.id = q.chapter_id
                        where s.source_id = :sourceId and (q.box = 0 or q.next_review is null or q.next_review <= :today)
                        group by q.chapter_id""")
                .param("sourceId", sourceId).param("today", Date.valueOf(today))
                .query((ResultSet row) -> {
                    due.put(row.getLong(1), row.getInt(2));
                });
        return due;
    }

    private static QuizQuestion mapRow(ResultSet row, int number) throws SQLException {
        Date nextReview = row.getDate("next_review");
        return new QuizQuestion(row.getLong("id"), row.getLong("chapter_id"), row.getString("section_title"),
                row.getString("question"), List.of(row.getString("options").split(OPTION_SEPARATOR, -1)),
                Arrays.stream(row.getString("answer").split(",")).map(Integer::valueOf).toList(),
                row.getString("explanation"), row.getString("comment"), row.getInt("box"),
                nextReview == null ? null : nextReview.toLocalDate());
    }
}
