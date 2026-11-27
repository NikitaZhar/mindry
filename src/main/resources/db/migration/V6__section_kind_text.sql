-- Раздел из вставленного текста Markdown вместо раздела из файла PDF (решение владельца 26.11).
-- Пробные разделы PDF удаляются вместе с файлами (lib_asset — on delete cascade).
delete from lib_section where kind = 'PDF';
alter table lib_section drop constraint lib_section_kind_check;
alter table lib_section add constraint lib_section_kind_check
    check (kind in ('LEARNING_PATH', 'MODULE', 'UNIT', 'TEXT'));
-- Исходный Markdown раздела — для будущей правки текста; HTML для показа — в content.
alter table lib_section add column markdown text;
