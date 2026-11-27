-- Раздел — пререквизит источника (например, learning paths AZ-900 для курса AZ-104):
-- в оглавлении стоит первым и помечен.
alter table lib_section add column prerequisite boolean not null default false;
