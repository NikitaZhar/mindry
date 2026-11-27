-- Разделы оглавления источника: learning path → модуль → unit (у MS Learn).
-- Дочерние разделы находятся по parent_id; текст хранится только у unit.
create table lib_section (
    id            bigserial primary key,
    source_id     bigint        not null references lib_source (id) on delete cascade,
    parent_id     bigint        references lib_section (id) on delete cascade,
    ord           int           not null,               -- порядок среди разделов одного родителя
    kind          varchar(16)   not null check (kind in ('LEARNING_PATH', 'MODULE', 'UNIT')),
    title         varchar(500)  not null,
    address       varchar(2000) not null,               -- адрес раздела на сайте
    summary       text,                                 -- описание раздела с сайта
    prerequisites text[],                               -- требования раздела, по пункту на элемент
    content       text,                                 -- очищенный HTML unit
    imported_at   timestamptz   not null default now(),
    unique (source_id, address)                         -- повторный импорт адреса заменяет раздел
);
create index lib_section_parent_idx on lib_section (parent_id);

-- Рисунки разделов, скачанные при импорте: материал не зависит от сайта.
create table lib_asset (
    id           bigserial primary key,
    section_id   bigint        not null references lib_section (id) on delete cascade,
    source_url   varchar(2000) not null,
    content_type varchar(100)  not null,
    data         bytea         not null,
    unique (section_id, source_url)
);
