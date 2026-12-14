-- Пункт учебного плана (технический проект §3б, п. 2.1, 2.4; стенограмма §202): постоянный номер пункта. Сам пункт —
-- заголовок в тексте плана (study_topic.plan) с меткой «<!-- пункт N -->»; строка здесь — только номер, к которому
-- следующими срезами привязываются теория, квиз, упражнения и история: переименование и перестановка заголовка номер
-- не меняют. Удаление темы удаляет её пункты.
create table study_item (
    id       bigserial primary key,
    topic_id bigint    not null references study_topic (id) on delete cascade
);
create index study_item_topic_idx on study_item (topic_id);
