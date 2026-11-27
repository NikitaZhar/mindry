-- Вопросы главы (Quiz) и их повторение по коробкам. Глава — раздел источника с ролью «глава»; раздел вопроса
-- хранится названием: при правке главы разделы пересоздаются с новыми номерами, а названия остаются.
-- box: 0 — новый (ещё не отвечен), 1–6 — коробки с интервалами 1, 3, 7, 14, 30, 60 дней.
create table quiz_question (
    id            bigserial primary key,
    chapter_id    bigint  not null references lib_section (id) on delete cascade,
    ord           integer not null,
    section_title text    not null,
    question      text    not null,
    options       text[]  not null,
    answer        integer[] not null,
    explanation   text    not null,
    comment       text,
    box           integer not null default 0 check (box between 0 and 6),
    next_review   date,
    answered_at   timestamptz,
    unique (chapter_id, question)
);
create index quiz_question_chapter_idx on quiz_question (chapter_id);
