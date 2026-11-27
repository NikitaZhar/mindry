-- Один модуль MS Learn входит в несколько learning paths (например, «Describe the core architectural components
-- of Azure» — в AZ-900 и в AZ-104). Адрес не повторяется только среди разделов одного родителя, а не во всём
-- источнике. nulls not distinct: у разделов верхнего уровня parent_id пуст, и они тоже не повторяются.
alter table lib_section drop constraint lib_section_source_id_address_key;
alter table lib_section add constraint lib_section_parent_address_key
    unique nulls not distinct (source_id, parent_id, address);
