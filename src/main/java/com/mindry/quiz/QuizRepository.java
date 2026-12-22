package com.mindry.quiz;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collection;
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
            select id, block_id, section_title, question, array_to_string(options, E'\\n') as options,
                   array_to_string(answer, ',') as answer, explanation, comment, box, next_review
            from quiz_question""";
    private static final String OPTION_SEPARATOR = "\n";
    /** Между текстами вопросов в одной строке — служебный знак с кодом 31: в самом тексте бывает перевод строки (код, §252). */
    private static final String QUESTION_SEPARATOR = "\u001F";

    private final JdbcClient jdbc;

    public QuizRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** @return вопросы блока по порядку файла */
    public List<QuizQuestion> findByBlock(long blockId) {
        return jdbc.sql(SELECT + " where block_id = :blockId order by ord").param("blockId", blockId)
                .query(QuizRepository::mapRow).list();
    }

    public Optional<QuizQuestion> findById(long id) {
        return jdbc.sql(SELECT + " where id = :id").param("id", id).query(QuizRepository::mapRow).optional();
    }

    /**
     * Добавляет вопрос или, если в блоке уже есть вопрос с этим текстом, обновляет его содержание и
     * начинает повторение заново: вопрос снова новый (§250). Комментарий остаётся.
     */
    public void save(long blockId, int ord, QuizFile.Item item) {
        jdbc.sql("""
                        insert into quiz_question (block_id, ord, section_title, question, options, answer, explanation)
                        values (:blockId, :ord, :section, :question, string_to_array(:options, E'\\n'),
                                string_to_array(:answer, ',')::integer[], :explanation)
                        on conflict (block_id, question) do update
                        set ord = excluded.ord, section_title = excluded.section_title, options = excluded.options,
                            answer = excluded.answer, explanation = excluded.explanation,
                            box = 0, next_review = null, answered_at = null""")
                .param("blockId", blockId)
                .param("ord", ord)
                .param("section", item.section().strip())
                .param("question", item.question().strip())
                .param("options", item.options().stream().map(String::strip).collect(Collectors.joining(OPTION_SEPARATOR)))
                .param("answer", item.answer().stream().map(String::valueOf).collect(Collectors.joining(",")))
                .param("explanation", item.explanation().strip())
                .update();
    }

    /** Меняет содержание вопроса; раздел, коробка, дата показа и комментарий остаются. */
    public void update(long id, QuizFile.Item item) {
        jdbc.sql("""
                        update quiz_question set question = :question, options = string_to_array(:options, E'\\n'),
                               answer = string_to_array(:answer, ',')::integer[], explanation = :explanation
                        where id = :id""")
                .param("question", item.question())
                .param("options", String.join(OPTION_SEPARATOR, item.options()))
                .param("answer", item.answer().stream().map(String::valueOf).collect(Collectors.joining(",")))
                .param("explanation", item.explanation())
                .param("id", id).update();
    }

    /** Удаляет вопросы блока, которых нет среди этих текстов. */
    public void deleteOthers(long blockId, List<String> questions) {
        jdbc.sql("delete from quiz_question where block_id = :blockId and not (question = any(string_to_array(:questions, chr(31))))")
                .param("blockId", blockId)
                .param("questions", String.join(QUESTION_SEPARATOR, questions))
                .update();
    }

    /** Записывает ответ: новая коробка и время следующего показа. */
    public void updateReview(long id, int box, LocalDateTime nextReview) {
        jdbc.sql("update quiz_question set box = :box, next_review = :nextReview, answered_at = now() where id = :id")
                .param("box", box).param("nextReview", Timestamp.valueOf(nextReview)).param("id", id).update();
    }

    /** @param comment комментарий; пустой — удаляется */
    public void updateComment(long id, String comment) {
        jdbc.sql("update quiz_question set comment = :comment where id = :id")
                .param("comment", comment == null || comment.isBlank() ? null : comment.strip()).param("id", id).update();
    }

    /** Удаляет все вопросы блока с историей ответов — флажок снят (технический проект §0б, п. 14). */
    public void deleteBlock(long blockId) {
        jdbc.sql("delete from quiz_question where block_id = :blockId").param("blockId", blockId).update();
    }

    /** Удаляет вопрос. */
    public void delete(long id) {
        jdbc.sql("delete from quiz_question where id = :id").param("id", id).update();
    }

    /**
     * Переносит вопросы блока {@code from} в конец блока {@code to} с историей ответов. Вопрос, чей текст в
     * {@code to} уже есть, удаляется: в блоке текст вопроса не повторяется.
     */
    public void moveBlock(long from, long to) {
        jdbc.sql("""
                        update quiz_question set block_id = :to,
                               ord = ord + (select coalesce(max(ord) + 1, 0) from quiz_question where block_id = :to)
                        where block_id = :from and question not in (select question from quiz_question where block_id = :to)""")
                .param("from", from).param("to", to).update();
        deleteBlock(from);
    }

    /** Переносит вопрос в блок {@code to} с историей ответов, на место {@code ord}. */
    public void moveQuestion(long id, long to, int ord) {
        jdbc.sql("update quiz_question set block_id = :to, ord = :ord where id = :id")
                .param("to", to).param("ord", ord).param("id", id).update();
    }

    /**
     * Удаляет вопросы источника, чьего заголовка в блоке больше нет — ни названия узла с флажком, ни узла или
     * заголовка внутри текста под ним (технический проект §0б, п. 16), и вопросы узлов без флажка. Заголовки
     * сравниваются без регистра и лишних пробелов, как при загрузке файла.
     */
    public void prune(long sourceId) {
        jdbc.sql("""
                        with recursive covered (block_id, id) as (
                            select id, id from lib_section where source_id = :sourceId and quiz
                            union all
                            select covered.block_id, child.id from lib_section child join covered on child.parent_id = covered.id)
                        delete from quiz_question q using lib_section block
                        where block.id = q.block_id and block.source_id = :sourceId
                          and (not block.quiz or not exists (
                                select 1 from covered join lib_section node on node.id = covered.id
                                where covered.block_id = q.block_id
                                  and lower(trim(regexp_replace(node.title, '[[:space:]' || chr(160) || ']+', ' ', 'g')))
                                    = lower(trim(regexp_replace(q.section_title, '[[:space:]' || chr(160) || ']+', ' ', 'g')))))""")
                .param("sourceId", sourceId).update();
    }

    /** @return сколько вопросов пора повторить, по блокам источника; блоки без таких вопросов не попадают */
    public Map<Long, Integer> dueByBlock(long sourceId, LocalDateTime now) {
        Map<Long, Integer> due = new HashMap<>();
        jdbc.sql("""
                        select q.block_id, count(*) from quiz_question q join lib_section s on s.id = q.block_id
                        where s.source_id = :sourceId and (q.box = 0 or q.next_review is null or q.next_review <= :now)
                        group by q.block_id""")
                .param("sourceId", sourceId).param("now", Timestamp.valueOf(now))
                .query((ResultSet row) -> {
                    due.put(row.getLong(1), row.getInt(2));
                });
        return due;
    }

    /**
     * @param blockIds узлы, не пусто ({@code in ()} без значений — ошибка SQL)
     * @return состояние вопросов по блокам; узел без флажка «Вопросы» или без вопросов не попадает
     */
    public Map<Long, BlockState> states(Collection<Long> blockIds, LocalDateTime now) {
        Map<Long, BlockState> states = new HashMap<>();
        jdbc.sql("""
                        select q.block_id, count(*), count(*) filter (where q.box > 0),
                               count(*) filter (where q.box = 0 or q.next_review is null or q.next_review <= :now),
                               min(q.next_review) filter (where q.box > 0)
                        from quiz_question q join lib_section s on s.id = q.block_id
                        where s.quiz and q.block_id in (:ids)
                        group by q.block_id""")
                .param("ids", blockIds).param("now", Timestamp.valueOf(now))
                .query((ResultSet row) -> {
                    Timestamp next = row.getTimestamp(5);
                    states.put(row.getLong(1), new BlockState(row.getInt(2), row.getInt(3), row.getInt(4),
                            next == null ? null : next.toLocalDateTime()));
                });
        return states;
    }

    private static QuizQuestion mapRow(ResultSet row, int number) throws SQLException {
        Timestamp nextReview = row.getTimestamp("next_review");
        QuizFile.Item item = new QuizFile.Item(row.getString("section_title"), row.getString("question"),
                List.of(row.getString("options").split(OPTION_SEPARATOR, -1)),
                Arrays.stream(row.getString("answer").split(",")).map(Integer::valueOf).toList(), row.getString("explanation"));
        return new QuizQuestion(row.getLong("id"), row.getLong("block_id"), item, row.getString("comment"),
                new QuizQuestion.Repetition(row.getInt("box"), nextReview == null ? null : nextReview.toLocalDateTime()));
    }
}
