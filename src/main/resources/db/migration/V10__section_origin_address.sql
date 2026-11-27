-- Адрес у раздела из веб-страницы — адрес этой страницы («Открыть оригинал»), а не служебный «text:…».
-- Одна и та же страница может быть добавлена в одно место дважды (например, при пробах), поэтому адрес не
-- повторяется только у разделов MS Learn — по нему повторный импорт находит и заменяет раздел.
alter table lib_section drop constraint lib_section_parent_address_key;
create unique index lib_section_parent_address_key on lib_section (source_id, parent_id, address) nulls not distinct
    where kind in ('LEARNING_PATH', 'MODULE', 'UNIT');
