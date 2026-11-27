package com.mindry.topic;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Доступ к таблицам {@code topic}, {@code topic_block}, {@code topic_item} явным SQL. */
@Repository
public class TopicRepository {

    private final JdbcClient jdbc;

    public TopicRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** @return темы по названию */
    public List<Topic> findAll() {
        return jdbc.sql("select id, title from topic order by lower(title)")
                .query((row, number) -> new Topic(row.getLong("id"), row.getString("title"))).list();
    }

    public Optional<Topic> findById(long id) {
        return jdbc.sql("select id, title from topic where id = :id").param("id", id)
                .query((row, number) -> new Topic(row.getLong("id"), row.getString("title"))).optional();
    }

    /** @return есть тема с таким названием (без учёта регистра) */
    public boolean existsTitle(String title) {
        return jdbc.sql("select count(*) from topic where lower(title) = lower(:title)").param("title", title)
                .query(Integer.class).single() > 0;
    }

    public long insert(String title) {
        return jdbc.sql("insert into topic (title) values (:title) returning id").param("title", title)
                .query(Long.class).single();
    }

    public void delete(long id) {
        jdbc.sql("delete from topic where id = :id").param("id", id).update();
    }

    /** @return блоки темы по порядку, у каждого — источники по порядку */
    public List<TopicBlock> findBlocks(long topicId) {
        Map<Long, String> titles = new LinkedHashMap<>();
        jdbc.sql("select id, title from topic_block where topic_id = :topicId order by ord").param("topicId", topicId)
                .query(row -> {
                    titles.put(row.getLong("id"), row.getString("title"));
                });
        Map<Long, List<TopicItem>> items = new LinkedHashMap<>();
        titles.keySet().forEach(id -> items.put(id, new ArrayList<>()));
        jdbc.sql("""
                        select i.block_id, i.title, i.note, i.section_id, i.url from topic_item i
                        join topic_block b on b.id = i.block_id where b.topic_id = :topicId order by i.block_id, i.ord""")
                .param("topicId", topicId)
                .query(row -> {
                    Long section = row.getObject("section_id", Long.class);
                    items.get(row.getLong("block_id")).add(new TopicItem(row.getString("title"), row.getString("note"),
                            section, row.getString("url")));
                });
        List<TopicBlock> blocks = new ArrayList<>();
        titles.forEach((id, title) -> blocks.add(new TopicBlock(title, List.copyOf(items.get(id)))));
        return blocks;
    }

    /** Удаляет все блоки темы (с источниками) — перед загрузкой нового состава. */
    public void deleteBlocks(long topicId) {
        jdbc.sql("delete from topic_block where topic_id = :topicId").param("topicId", topicId).update();
    }

    public long insertBlock(long topicId, int ord, String title) {
        return jdbc.sql("insert into topic_block (topic_id, ord, title) values (:topicId, :ord, :title) returning id")
                .param("topicId", topicId).param("ord", ord).param("title", title)
                .query(Long.class).single();
    }

    public void insertItem(long blockId, int ord, TopicItem item) {
        jdbc.sql("""
                        insert into topic_item (block_id, ord, title, note, section_id, url)
                        values (:blockId, :ord, :title, :note, :sectionId, :url)""")
                .param("blockId", blockId).param("ord", ord).param("title", item.title())
                .param("note", item.note()).param("sectionId", item.sectionId()).param("url", item.url())
                .update();
    }
}
