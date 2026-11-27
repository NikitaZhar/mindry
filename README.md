# Mindry

Личная библиотека учебных источников (книги, курсы, документация, статьи, сайты) и подготовка по ним к целям.
Локальное веб-приложение для одного пользователя, без авторизации.

## Состояние

- Шаг 1 — Библиотека: источники по группам технологии, добавление, карточка источника, изменение, удаление.
- Шаг 2 — Оглавление источника: импорт раздела MS Learn по адресу (learning path, модуль или unit) с текстом,
  рисунками, таблицами и обеими версиями кода (Azure CLI и PowerShell); страница фрагмента для чтения.
- Шаг 3 — Фрагмент книги PDF: в окне «Добавить раздел» режим «Скопировать фрагмент» — файл и страницы; текст
  собирается в Markdown по шрифтам (код — по моноширинному шрифту, с отступами; заголовки; рисунки; таблицы —
  картинками), открывается для правки с предпросмотром и сохраняется разделами по заголовкам.
Текущий шаг — [`docs/next-step.md`](docs/next-step.md), история — [`docs/project-notes.md`](docs/project-notes.md).

## Стек

Java 21 · Spring Boot 3.5 (Spring MVC, Thymeleaf, Bean Validation, JdbcClient) · jsoup · commonmark-java · Apache PDFBox · Flyway · PostgreSQL 17 (образ `pgvector/pgvector:pg17`) в Docker Compose · Maven.

## Запуск

```bash
docker compose up -d     # база на localhost:5435
mvn spring-boot:run      # приложение на http://localhost:8080
```

Параметры подключения меняются переменными окружения `MINDRY_DB_PORT`, `MINDRY_DB_USER`, `MINDRY_DB_PASSWORD`, `MINDRY_PORT`
(значения по умолчанию — в `src/main/resources/application.yml` и `compose.yaml`).
Импорт обращается к `learn.microsoft.com` — приложению нужен выход в интернет.

## Документы

- [`docs/knowledge-path v4.4.md`](docs/knowledge-path%20v4.4.md) — описание и постановка задачи
- [`docs/концепция — курс по запросу.md`](docs/концепция%20—%20курс%20по%20запросу.md) — концепция 3.0
- [`docs/mindry технический проект.md`](docs/mindry%20технический%20проект.md) — технический проект
- [`docs/working-contract.md`](docs/working-contract.md) — рабочий контракт
