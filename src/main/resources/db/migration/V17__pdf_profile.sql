-- Профиль книги PDF нового разбора (технический проект §5а): один на источник, строится по всем страницам файла
-- один раз и берётся для каждого следующего фрагмента, пока совпадают отпечаток файла и отпечаток кода разбора.
-- Другой файл или изменённый код разбора — профиль строится заново и перезаписывает строку.
create table lib_pdf_profile (
    source_id  bigint      primary key references lib_source (id) on delete cascade,
    sha256     varchar(64) not null,   -- SHA-256 содержимого файла, 64 шестнадцатеричных знака
    page_count integer     not null,   -- страниц в файле
    code       varchar(64) not null,   -- SHA-256 классов пакета com.mindry.pdfparse, которыми профиль построен
    profile    jsonb       not null,   -- BookProfile в JSON
    created_at timestamptz not null default now()
);
