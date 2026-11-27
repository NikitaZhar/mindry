-- Темы (подбиблиотеки): каркас темы — блоки по порядку, в блоке — источники с пометкой «где искать».
-- Источник — глава или раздел библиотеки (section_id) или внешняя ссылка, ещё не загруженная (url).
-- Название пункта хранится всегда: если раздел библиотеки удалят, пункт останется — без ссылки.
create table topic (
    id         bigserial primary key,
    title      varchar(300) not null unique,
    created_at timestamptz  not null default now()
);

create table topic_block (
    id       bigserial primary key,
    topic_id bigint  not null references topic (id) on delete cascade,
    ord      integer not null,
    title    varchar(300) not null
);
create index topic_block_topic_idx on topic_block (topic_id);

create table topic_item (
    id         bigserial primary key,
    block_id   bigint  not null references topic_block (id) on delete cascade,
    ord        integer not null,
    title      text    not null,
    note       text,
    section_id bigint  references lib_section (id) on delete set null,
    url        text
);
create index topic_item_block_idx on topic_item (block_id);
