-- Раздел из файла PDF, загруженного пользователем: файл хранится в lib_asset, страница раздела показывает его.
alter table lib_section drop constraint lib_section_kind_check;
alter table lib_section add constraint lib_section_kind_check
    check (kind in ('LEARNING_PATH', 'MODULE', 'UNIT', 'PDF'));
