-- План темы обучения — дерево любой глубины (блок → этап → раздел → …, уровней столько, сколько в плане).
-- Узлы одного родителя упорядочены по ord; parent_id null — верхний уровень плана темы.
create table study_node (
    id        bigserial    primary key,
    topic_id  bigint       not null references study_topic (id) on delete cascade,
    parent_id bigint       references study_node (id) on delete cascade,
    ord       int          not null,
    title     varchar(500) not null,
    note      text         not null default ''    -- текст узла Markdown: цель этапа, «проверь себя» и т.п.
);
create index study_node_topic_idx on study_node (topic_id);
create index study_node_parent_idx on study_node (parent_id);

-- Материал узла — строка списка плана: «📘 [Describe cloud concepts](https://…)», «📗 K гл. 14».
create table study_material (
    id      bigserial     primary key,
    node_id bigint        not null references study_node (id) on delete cascade,
    ord     int           not null,
    text    text          not null,               -- строка Markdown как в плане
    url     varchar(2000)                         -- адрес первой ссылки строки; null — ссылки нет
);
create index study_material_node_idx on study_material (node_id);
