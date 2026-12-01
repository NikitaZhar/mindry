-- Узел источника — отдельный (своя страница, в списке на странице родителя) или заголовок внутри текста узла над ним
-- (решение владельца 01.12.2026, технический проект §0б). До этого отдельность выводилась из вида раздела и глубины
-- (SectionRole): подтема, глава и раздел — со своей страницей, подраздел — на странице раздела. Здесь она
-- записывается теми же правилами для уже загруженных разделов, дальше её задаёт загрузка.
alter table lib_section add column page boolean not null default true;

with recursive tree (id, role) as (
    select id, case when kind in ('LEARNING_PATH', 'PART') then 'SUBTOPIC' else 'CHAPTER' end
    from lib_section
    where parent_id is null
    union all
    select child.id,
           case when child.kind in ('LEARNING_PATH', 'PART') then 'SUBTOPIC'
                when child.kind = 'MODULE' then 'CHAPTER'
                when parent.role = 'SUBTOPIC' then 'CHAPTER'
                when parent.role = 'CHAPTER' then 'SECTION'
                else 'SUBSECTION' end
    from lib_section child
    join tree parent on child.parent_id = parent.id
)
update lib_section set page = false where id in (select id from tree where role = 'SUBSECTION');
