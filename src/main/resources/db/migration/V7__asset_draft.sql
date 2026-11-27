-- Рисунки фрагмента PDF сохраняются при чтении файла, до сохранения разделов (черновик в редакторе):
-- такой рисунок принадлежит источнику, а раздел получает при сохранении текста.
alter table lib_asset add column source_id bigint references lib_source (id) on delete cascade;
update lib_asset a set source_id = s.source_id from lib_section s where s.id = a.section_id;
alter table lib_asset alter column source_id set not null;
alter table lib_asset alter column section_id drop not null;
create index lib_asset_source_idx on lib_asset (source_id);
