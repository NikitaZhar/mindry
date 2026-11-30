-- Тема обучения (раздел «Обучение»): то, что изучается или повторяется, — от отдельной темы до программы
-- вроде «Java в Azure». План темы (этапы) — следующие срезы.
create table study_topic (
    id         bigserial primary key,
    title      varchar(300) not null,
    state      varchar(16)  not null
               check (state in ('STUDYING', 'REVIEWING', 'POSTPONED', 'DONE')),
    created_at timestamptz  not null default now()
);
