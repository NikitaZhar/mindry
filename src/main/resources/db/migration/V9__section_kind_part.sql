-- Подтема любого источника (часть книги, часть документации): группа глав или других подтем, может иметь
-- вводный текст. У MS Learn подтема — learning path (решение владельца 27.11).
alter table lib_section drop constraint lib_section_kind_check;
alter table lib_section add constraint lib_section_kind_check
    check (kind in ('LEARNING_PATH', 'MODULE', 'UNIT', 'TEXT', 'PART'));
