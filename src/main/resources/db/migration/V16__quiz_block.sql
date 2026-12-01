-- Флажок «Вопросы» на узле (технический проект §0б, п. 11–16): блок вопросов покрывает текст узла и всё под ним.
-- Флажок получают узлы, у которых уже есть вопросы (до этого — только главы); вложенных среди них нет.
alter table lib_section add column quiz boolean not null default false;
update lib_section set quiz = true where id in (select distinct chapter_id from quiz_question);

-- Вопросы принадлежат блоку, а не главе.
alter table quiz_question rename column chapter_id to block_id;
alter index quiz_question_chapter_idx rename to quiz_question_block_idx;
