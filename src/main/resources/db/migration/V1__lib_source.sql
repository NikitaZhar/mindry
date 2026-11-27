-- Источник библиотеки: книга, курс, документация, статья или сайт.
create table lib_source (
    id              bigserial primary key,
    title           varchar(300)  not null,
    kind            varchar(16)   not null
                    check (kind in ('BOOK', 'COURSE', 'DOCUMENTATION', 'ARTICLE', 'WEBSITE')),
    technology      varchar(100)  not null,   -- по нему группируется Библиотека
    product_version varchar(100),             -- «Java 21», «Spring Boot 3.5»
    address         varchar(2000) unique,     -- ссылка или имя файла; один адрес — один источник
    added_on        date          not null,
    created_at      timestamptz   not null default now()
);
