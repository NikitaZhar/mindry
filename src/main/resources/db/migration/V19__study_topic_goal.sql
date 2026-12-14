-- Тема обучения (технический проект §3б, п. 1; стенограмма §201): цель и срок; состояний темы
-- (Изучаю, Повторяю, Отложено, Завершено) больше нет — решение владельца 14.12.2026.
alter table study_topic drop column state;
-- Цель — свободный текст («сдать AZ-104»); null — цель не указана.
alter table study_topic add column goal varchar(1000);
-- Срок — дата (например, экзамена); null — срока нет.
alter table study_topic add column deadline date;
