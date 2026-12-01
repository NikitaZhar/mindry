# Учебный план REST API: от простого к сложному

> Составлен 29.11.2026. Ориентирован на актуальные стандарты: **HTTP Semantics (RFC 9110)**, **OpenAPI 3.2** (сентябрь 2025), **Problem Details (RFC 9457)**, **OWASP API Security Top 10 2023**, **OAuth 2.1** (всё ещё IETF draft, не RFC).
> План покрывает три роли: **потребитель API** (вызывать и тестировать), **разработчик** (реализовать), **дизайнер или архитектор** (проектировать, защищать, развивать). Связка с Azure (AZ-104) дана в Приложении A.

---

## Содержание

- [Часть A. Анализ источников](#часть-a-анализ-источников)
  - [A.1 Книги: сравнение содержания](#a1-книги-сравнение-содержания)
  - [A.2 Курсы и тренинги](#a2-курсы-и-тренинги)
  - [A.3 Стандарты и гайдлайны (первоисточники)](#a3-стандарты-и-гайдлайны-первоисточники)
  - [A.4 Матрица покрытия тем](#a4-матрица-покрытия-тем)
  - [A.5 Выводы: что брать и в каком порядке](#a5-выводы-что-брать-и-в-каком-порядке)
- [Часть B. Учебный план](#часть-b-учебный-план)
  - [Этап 0. Пререквизиты](#этап-0-пререквизиты)
  - [Этап 1. Что такое API и REST](#этап-1-что-такое-api-и-rest)
  - [Этап 2. HTTP глубоко](#этап-2-http-глубоко)
  - [Этап 3. Потребление API: curl, Postman, код](#этап-3-потребление-api-curl-postman-код)
  - [Этап 4. Основы дизайна REST API](#этап-4-основы-дизайна-rest-api)
  - [Этап 5. Контракт: OpenAPI и JSON Schema](#этап-5-контракт-openapi-и-json-schema)
  - [Этап 6. Реализация своего API](#этап-6-реализация-своего-api)
  - [Этап 7. Аутентификация и авторизация](#этап-7-аутентификация-и-авторизация)
  - [Этап 8. Продвинутые паттерны дизайна](#этап-8-продвинутые-паттерны-дизайна)
  - [Этап 9. Тестирование API](#этап-9-тестирование-api)
  - [Этап 10. Безопасность API (OWASP)](#этап-10-безопасность-api-owasp)
  - [Этап 11. Эволюция, версионирование, governance](#этап-11-эволюция-версионирование-governance)
  - [Этап 12. Эксплуатация: gateway, производительность, наблюдаемость](#этап-12-эксплуатация-gateway-производительность-наблюдаемость)
  - [Этап 13. За пределами REST: выбор стиля API](#этап-13-за-пределами-rest-выбор-стиля-api)
  - [Этап 14. Capstone-проект](#этап-14-capstone-проект)
- [Часть C. Расписание и чек-лист](#часть-c-расписание-и-чек-лист)
- [Приложение A. REST API в Azure (связка с AZ-104)](#приложение-a-rest-api-в-azure-связка-с-az-104)
- [Приложение B. Сводный список ссылок](#приложение-b-сводный-список-ссылок)

---

# Часть A. Анализ источников

## A.1 Книги: сравнение содержания

| # | Книга | Год | Уровень | О чём по сути | Вердикт |
|---|---|---|---|---|---|
| 1 | **Arnaud Lauret. *The Design of Web APIs*, 2nd ed.** (Manning, 536 стр.) — [Manning](https://manning.com/books/the-design-of-web-apis-second-edition) · [O'Reilly](https://www.oreilly.com/library/view/-/9781633438149/) | 2025 | Начальный → средний | REST и HTTP через призму дизайна, OpenAPI 3.x + JSON Schema, безопасность, эффективность, эволюция, автоматизация гайдлайнов. 70+ упражнений с решениями | **Основная книга плана.** Есть русский перевод (по данным Manning) |
| 2 | **JJ Geewax. *API Design Patterns*** (Manning, 480 стр.) — [Manning](https://www.manning.com/books/api-design-patterns) | 2021 | Средний → продвинутый | Каталог паттернов Google (AIP): именование, иерархия ресурсов, standard и custom methods, field masks, LRO, пагинация, фильтрация, batch, versioning, soft delete, дедупликация, revisions, retries | **Вторая книга**, для этапа 8 |
| 3 | **Lukasz Dynowski, Marcin Dulak. *Learning API Styles*** (O'Reilly, ~400 стр.) — [O'Reilly](https://www.oreilly.com/library/view/-/9781098153984/) | 2025 | Средний | Сравнение REST, GraphQL, gRPC, webhooks, WebSocket и messaging. Сетевые и веб-протоколы, реализация, безопасность | Для этапов 2 и 13 (выбор стиля) |
| 4 | **James Higginbotham. *Principles of Web API Design*** (Addison-Wesley, 368 стр.) — [O'Reilly](https://www.oreilly.com/library/view/-/9780137355754/) | 2021 | Начальный → средний | Процесс ADDR (Align-Define-Design-Refine), API-first, job stories, EventStorming, REST/RPC/async-дизайн, тестирование, документация, микросервисы | Для этапа 11 (процесс и governance) |
| 5 | **Andrzej Jarzyna, Samir Amzani. *RESTful API Design Patterns and Best Practices*** (Packt, 406 стр.) — [O'Reilly](https://www.oreilly.com/library/view/restful-api-design/9781835885284/) | 2025 | Средний → продвинутый | Паттерны, lifecycle management, OpenAPI-практики, анти-паттерны | Альтернатива Geewax, если ближе практический стиль |
| 6 | **Leonard Richardson, Mike Amundsen, Sam Ruby. *RESTful Web APIs*** (O'Reilly) | 2013 | Средний | Классика: hypermedia, HATEOAS, медиатипы, «настоящий» REST по Fielding | Для понимания теории; примеры устарели |
| 7 | **Mark Masse. *REST API Design Rulebook*** (O'Reilly, ~110 стр.) | 2011 | Начальный | Короткий свод правил: URI, методы, коды, заголовки | Быстрое чтение за вечер; местами спорно и устарело |
| 8 | **Brenda Jin, Saurabh Sahni, Amir Shevat. *Designing Web APIs*** (O'Reilly) | 2018 | Начальный → средний | Опыт Slack и Stripe: developer experience, масштабирование, ограничения, webhooks, docs | Хорошо для API как продукта |
| 9 | **Corey Ball. *Hacking APIs*** (No Starch Press) | 2022 | Средний | Пентест API: разведка, BOLA, injection, mass assignment, инструменты (Burp, Postman, Kiterunner) | Для этапа 10 (взгляд атакующего) |
| 10 | **Neil Madden. *API Security in Action*** (Manning) | 2020 | Продвинутый | Защита API изнутри: TLS, токены, JWT, OAuth2, capability-based security, rate limiting | Для этапа 10 (взгляд защитника) |
| 11 | **James Gough, Daniel Bryant, Matthew Auburn. *Mastering API Architecture*** (O'Reilly) | 2022 | Продвинутый | API gateway, service mesh, тестирование контрактов, эволюция архитектуры, cloud | Для этапа 12 |
| 12 | **Roy Fielding. *Architectural Styles and the Design of Network-based Software Architectures*, гл. 5** — [онлайн](https://ics.uci.edu/~fielding/pubs/dissertation/rest_arch_style.htm) | 2000 | Теория | Первоисточник REST: ограничения архитектурного стиля | Прочитать гл. 5 (~20 стр.) в этапе 1 |
| 13 | **Sourabh Sharma. *Modern API Development with Spring 6 and Spring Boot 3*, 2nd ed.** — [оглавление](https://www.oreilly.com/library/view/modern-api-development/9781804613276/B19349_TOC_ePub.xhtml) | 2023 | Средний | OpenAPI и реализация REST API, бизнес-логика, Spring Security и JWT, тестирование | Основная практическая книга для Java-трека. Главы 3–4, 6 и 8 читать по этапам |
| 14 | **Iuliana Cosmina, Rob Harrop, Chris Schaefer, Clarence Ho. *Pro Spring 6*** — [Apress](https://link.springer.com/book/10.1007/978-1-4842-8640-1) | 2023 | Средний → продвинутый | Spring MVC и REST, валидация, преобразование типов, транзакции и Spring Data | Выборочно в этапе 6 для понимания механизмов Spring |
| 15 | **Laurentiu Spilca. *Spring Security in Action*, 2nd ed.** — [Manning](https://www.manning.com/books/spring-security-in-action-second-edition) | 2024 | Средний → продвинутый | Архитектура Spring Security, авторизация запросов и методов, OAuth 2, тестирование безопасности | Выборочно в этапах 7 и 9, по мере настройки защиты API |

**Содержание основной книги (Lauret, 2nd ed.).** Структура книги совпадает со структурой этого плана, поэтому она выбрана основной:
- **Part 1:** 1 What is API design? · 2 Identifying API capabilities · 3 Observing operations from the REST angle · 4 Representing operations with HTTP · 5 Modeling data · 6 Describing HTTP operations with OpenAPI · 7 Describing data with JSON Schema in OpenAPI
- **Part 2:** 8 User-friendly, interoperable data · 9 …operations · 10 …operation flows · 11 …APIs
- **Part 3:** 12 Designing a secure API · 13 Designing an efficient API · 14 Adapting the API design to the context · 15 Modifying an API
- **Part 4:** 16 Facilitating design decision-making · 17 Optimizing an OpenAPI document · 18 Automating API design guidelines · 19 Enriching API design artifacts

**Содержание второй книги (Geewax).** Части: 1 Introduction · 2 Design principles (naming, resource scope and hierarchy, data types) · 3 Fundamentals (resource identification, standard methods, partial updates and field masks, custom methods, LRO, rerunnable jobs) · 4 Resource relationships (singleton, cross-references, association, add/remove, polymorphism) · 5 Collective operations (copy/move, batch, criteria-based deletion, anonymous writes, pagination, filtering, import/export) · 6 Safety and security (versioning, soft deletion, request deduplication, validation, resource revisions, request retrial, request authentication).

## A.2 Курсы и тренинги

| Ресурс | Формат | Цена | Для чего | Оценка |
|---|---|---|---|---|
| **Postman Academy: API Fundamentals Student Expert** — [academy.postman.com](https://academy.postman.com/postman-api-fundamentals-student-expert-certification-1) | Интерактивный курс + бейдж | Бесплатно | Первые шаги: что такое API, запросы, переменные, скрипты, коллекции | **Лучший старт для потребителя API** |
| **Postman Academy** (остальные модули) — [academy.postman.com](https://academy.postman.com) | Модули по ролям | Бесплатно | Тестирование, mock, мониторинг | Для этапов 3 и 9 |
| **MDN: HTTP** — [developer.mozilla.org/docs/Web/HTTP](https://developer.mozilla.org/en-US/docs/Web/HTTP) | Документация с примерами | Бесплатно | Методы, коды, заголовки, кэширование, CORS, cookies | **Лучший справочник по HTTP** |
| **OpenAPI Initiative: Learn** — [learn.openapis.org](https://learn.openapis.org/) | Официальный tutorial | Бесплатно | OpenAPI с нуля | Для этапа 5 |
| **Microsoft Learn: Web API с ASP.NET Core** — [модуль](https://learn.microsoft.com/en-us/training/modules/build-web-api-aspnet-core/) · [Minimal API tutorial](https://learn.microsoft.com/en-us/aspnet/core/tutorials/min-web-api) | Текст + sandbox | Бесплатно | Реализация на C# | Для этапа 6 (трек .NET) |
| **FastAPI Tutorial** — [fastapi.tiangolo.com/tutorial](https://fastapi.tiangolo.com/tutorial/) | Документация-учебник | Бесплатно | Реализация на Python с автогенерацией OpenAPI | Для этапа 6 (трек Python), лучший tutorial фреймворка |
| **Azure Architecture Center: Web API design** — [best practices](https://learn.microsoft.com/en-us/azure/architecture/best-practices/api-design) · [implementation](https://learn.microsoft.com/en-us/azure/architecture/best-practices/api-implementation) | Статьи | Бесплатно | Конспект хороших практик от Microsoft | Для этапа 4 |
| **APIsec University** — [apisecuniversity.com](https://www.apisecuniversity.com/) | Видео-курсы | Бесплатно | API security, OWASP Top 10, пентест | Для этапа 10 |
| **OWASP crAPI** — [github.com/OWASP/crAPI](https://github.com/OWASP/crAPI) | Уязвимое учебное API | Бесплатно | Практика атак из OWASP Top 10 | Для этапа 10 |
| **Lauret: The Design of Web APIs (video edition)** — [O'Reilly](https://www.oreilly.com/videos/the-design-of/9781633438149VE/) | Видео-версия книги | Подписка | Альтернатива чтению | Опционально |
| **Microsoft Learn: Explore API Management** — [модуль](https://learn.microsoft.com/en-us/training/modules/explore-api-management/) | Текст | Бесплатно | API gateway в Azure | Для этапа 12 |

## A.3 Стандарты и гайдлайны (первоисточники)

| Документ | Статус | Зачем |
|---|---|---|
| [RFC 9110: HTTP Semantics](https://www.rfc-editor.org/rfc/rfc9110) | Internet Standard | Методы, коды, заголовки. Первоисточник для всего |
| [RFC 9111: HTTP Caching](https://www.rfc-editor.org/rfc/rfc9111) | Standard | Cache-Control, ETag, условные запросы |
| [RFC 9457: Problem Details for HTTP APIs](https://www.rfc-editor.org/rfc/rfc9457) | Proposed Standard, 2023 (заменил RFC 7807) | Единый формат ошибок |
| [OpenAPI Specification 3.2.0](https://spec.openapis.org/oas/v3.2) | Выпущен в сентябре 2025, обратно совместим с 3.1 | Контракт API |
| [JSON Schema](https://json-schema.org/) | — | Описание данных; OpenAPI 3.1+ полностью с ним совместим |
| [OAuth 2.0 (RFC 6749)](https://www.rfc-editor.org/rfc/rfc6749) + [Security BCP (RFC 9700)](https://www.rfc-editor.org/rfc/rfc9700) | Standard / BCP | Авторизация сегодня |
| [OAuth 2.1](https://datatracker.ietf.org/doc/draft-ietf-oauth-v2-1/) | Всё ещё Internet-Draft | Консолидация OAuth 2.0 + PKCE + BCP; изучать как целевое состояние |
| [OWASP API Security Top 10 — 2023](https://owasp.org/API-Security/editions/2023/en/0x11-t10/) | Актуальная редакция | Главные риски API |
| [Microsoft REST API Guidelines](https://github.com/microsoft/api-guidelines) (+ [Azure Guidelines](https://github.com/microsoft/api-guidelines/blob/vNext/azure/Guidelines.md)) | Корпоративный гайд | Azure и Graph: LRO, ошибки, версии, пагинация |
| [Google AIP](https://google.aip.dev/) | Корпоративный гайд | Основа книги Geewax; ресурсно-ориентированный дизайн |
| [Zalando RESTful API Guidelines](https://opensource.zalando.com/restful-api-guidelines/) | Корпоративный гайд | Самый подробный публичный гайд: MUST/SHOULD/MAY правила |
| [API Stylebook](http://apistylebook.com/) | Каталог | Сборник гайдлайнов разных компаний (автор — Lauret) |

## A.4 Матрица покрытия тем

● — глубоко, ◐ — частично, пусто — нет

| Тема | Lauret 2e | Geewax | API Styles | Higginbotham | MDN / RFC | Postman Academy | OWASP / Hacking APIs |
|---|---|---|---|---|---|---|---|
| Основы API, REST-ограничения | ● | ◐ | ● | ● | | ◐ | |
| HTTP: методы, коды, заголовки | ● | ◐ | ● | ◐ | ● | ◐ | |
| Потребление (curl, клиенты) | | | ◐ | | ◐ | ● | ◐ |
| Ресурсы, URI, именование | ● | ● | ◐ | ● | | | |
| OpenAPI, JSON Schema | ● | | ◐ | ◐ | | ◐ | |
| Ошибки (Problem Details) | ● | ◐ | ◐ | ◐ | ● | | |
| Пагинация, фильтрация | ◐ | ● | ◐ | ◐ | | | |
| LRO, batch, идемпотентность | ◐ | ● | ◐ | | ◐ | | |
| Кэширование, условные запросы | ● | ◐ | ● | | ● | | |
| AuthN / AuthZ (OAuth, JWT) | ● | ◐ | ● | ● | | ◐ | ● |
| Безопасность (OWASP) | ◐ | ◐ | ◐ | ◐ | | | ● |
| Тестирование | | | ◐ | ● | | ● | ◐ |
| Версионирование и эволюция | ● | ● | ◐ | ● | | | |
| Governance, linting гайдлайнов | ● | | ◐ | ● | | | |
| GraphQL / gRPC / async | ◐ | | ● | ● | | | |

**Пробелы, закрытые в плане отдельными ресурсами:** практическая реализация (FastAPI / ASP.NET Core / Spring Boot), контрактное и fuzz-тестирование (Schemathesis, Pact), нагрузочное тестирование (k6), наблюдаемость (OpenTelemetry), API gateway (Azure API Management), webhooks (Standard Webhooks), новые IETF-драфты (Idempotency-Key, RateLimit headers).

## A.5 Выводы: что брать и в каком порядке

1. **Ядро:** Lauret 2e (вся книга) + MDN HTTP + Postman Academy. Этого хватает, чтобы уверенно вызывать и проектировать API.
2. **Углубление:** Geewax (паттерны) + Zalando/Microsoft guidelines (проверка решений) + OpenAPI 3.2 spec.
3. **Безопасность:** OWASP API Top 10 2023 + crAPI + Hacking APIs или API Security in Action.
4. **Архитектура и выбор стиля:** Learning API Styles + Higginbotham + Mastering API Architecture.
5. Классику (Fielding гл. 5, Richardson Maturity Model) читать в начале, но коротко: это фундамент терминологии, а не руководство к действию.
6. **Для Java-трека:** после проектирования и проверки контракта «Библиотеки» пройти главы Sharma по реализации, защите и тестированию на этапах 6, 7 и 9 соответственно. Cosmina и Spilca использовать выборочно при работе над соответствующими задачами.

---

# Часть B. Учебный план

**Обозначения:** 📘 учебник/курс · 📄 стандарт/документация · 📗 книга (**L** = Lauret 2e, **G** = Geewax, **S** = Learning API Styles, **H** = Higginbotham) · 🛠 инструмент · 🧪 практика · ✅ проверь себя

---

## Этап 0. Пререквизиты
*~1 неделя; можно сократить при опыте*

### 0.1 Сеть и веб на уровне «как работает браузер»
- Клиент-сервер, DNS, TCP, порты, TLS (HTTPS) на концептуальном уровне
- 📘 [MDN: How the web works](https://developer.mozilla.org/en-US/docs/Learn_web_development/Getting_started/Web_standards/How_the_web_works)
- 📘 [MDN: What is a URL?](https://developer.mozilla.org/en-US/docs/Learn_web_development/Howto/Web_mechanics/What_is_a_URL): scheme, host, port, path, query, fragment
- ✅ Разберите URL `https://api.example.com:443/v1/orders?status=open&page=2#top` по частям.

### 0.2 Форматы данных
- 📄 [JSON (json.org)](https://www.json.org/json-en.html): типы, вложенность, массивы
- 📘 [MDN: Working with JSON](https://developer.mozilla.org/en-US/docs/Learn_web_development/Core/Scripting/JSON)
- Базово: YAML (на нём пишут OpenAPI) — 📄 [Learn YAML in Y minutes](https://learnxinyminutes.com/docs/yaml/)
- 🛠 [jq](https://jqlang.org/manual/): фильтрация JSON в терминале

### 0.3 Командная строка и один язык программирования
- Терминал (bash или PowerShell)
- Один язык на выбор: **Python** ([официальный tutorial](https://docs.python.org/3/tutorial/)), **C#** ([Learn: C# for beginners](https://learn.microsoft.com/en-us/dotnet/csharp/tour-of-csharp/)) или **Java** для трека Spring Boot. Для этапа 6 достаточно базового уровня: функции, классы, работа со словарями и коллекциями.
- Git: 📘 [Pro Git, гл. 1–3](https://git-scm.com/book/ru/v2) (есть на русском)

---

## Этап 1. Что такое API и REST
*~1 неделя*

### 1.1 Понятие API
- 📘 [Postman Academy: Intro to APIs / API Fundamentals Student Expert](https://academy.postman.com/postman-api-fundamentals-student-expert-certification-1), разделы «What are APIs?» и «Types of APIs»
- 📗 L гл. 1 «What is API design?» · S гл. 1 «API Concepts»
- Типы: публичные, партнёрские, внутренние; API как продукт

### 1.2 REST как архитектурный стиль
- 📄 [Fielding, гл. 5: REST](https://ics.uci.edu/~fielding/pubs/dissertation/rest_arch_style.htm). Ограничения: client-server, stateless, cacheable, uniform interface, layered system, code-on-demand.
- 📄 [Martin Fowler: Richardson Maturity Model](https://martinfowler.com/articles/richardsonMaturityModel.html): уровни 0–3
- 📗 L гл. 3 «Observing operations from the REST angle» · H гл. 7
- Нюанс: большинство «REST API» на практике соответствуют уровню 2 (ресурсы + HTTP-методы). Zalando, например, требует уровень 2, а уровень 3 (HATEOAS) делает опциональным.

### 1.3 Ресурсы и представления
- Ресурс ≠ таблица в БД ≠ объект в коде; представление (JSON) ≠ сам ресурс
- 📗 L гл. 2 «Identifying API capabilities» · H гл. 1 (разделы о resource-based design)

✅ Объясните своими словами: почему stateless важен для масштабирования? Чем ресурс отличается от модели данных? На каком уровне RMM находится API, где всё делается через `POST /api`?

---

## Этап 2. HTTP глубоко
*~1–2 недели. Самый важный фундамент: 80% ошибок в дизайне API — это непонимание HTTP*

### 2.1 Структура запроса и ответа
- 📘 [MDN: Overview of HTTP](https://developer.mozilla.org/en-US/docs/Web/HTTP/Guides/Overview) · [HTTP messages](https://developer.mozilla.org/en-US/docs/Web/HTTP/Guides/Messages)
- Стартовая строка, заголовки, тело; HTTP/1.1, HTTP/2, HTTP/3 (на уровне понятий)
- 📗 S гл. 3–4 (сетевые и веб-протоколы)

### 2.2 Методы и их свойства
- 📘 [MDN: HTTP request methods](https://developer.mozilla.org/en-US/docs/Web/HTTP/Reference/Methods)
- 📄 [RFC 9110 §9: Methods](https://www.rfc-editor.org/rfc/rfc9110#section-9): **safe** и **idempotent** методы
- GET, POST, PUT, PATCH, DELETE, HEAD, OPTIONS. Новый метод **QUERY** (IETF draft, уже поддержан в OpenAPI 3.2)
- 📄 [RFC 5789: PATCH](https://www.rfc-editor.org/rfc/rfc5789) · [JSON Merge Patch (RFC 7396)](https://www.rfc-editor.org/rfc/rfc7396) · [JSON Patch (RFC 6902)](https://www.rfc-editor.org/rfc/rfc6902)
- 📗 L гл. 4 «Representing operations with HTTP»

### 2.3 Коды состояния
- 📘 [MDN: HTTP response status codes](https://developer.mozilla.org/en-US/docs/Web/HTTP/Reference/Status)
- 📄 [RFC 9110 §15](https://www.rfc-editor.org/rfc/rfc9110#section-15)
- Обязательный минимум: 200, 201 (+ Location), 202, 204, 301/302/304, 400, 401 vs 403, 404, 405, 409, 412, 415, 422, 429, 500, 502, 503, 504

### 2.4 Заголовки и content negotiation
- 📘 [MDN: HTTP headers](https://developer.mozilla.org/en-US/docs/Web/HTTP/Reference/Headers) · [Content negotiation](https://developer.mozilla.org/en-US/docs/Web/HTTP/Guides/Content_negotiation)
- Content-Type, Accept, Authorization, Location, Retry-After, ETag, If-Match, If-None-Match, Cache-Control

### 2.5 Кэширование и условные запросы
- 📘 [MDN: HTTP caching](https://developer.mozilla.org/en-US/docs/Web/HTTP/Guides/Caching) · [Conditional requests](https://developer.mozilla.org/en-US/docs/Web/HTTP/Guides/Conditional_requests)
- 📄 [RFC 9111: HTTP Caching](https://www.rfc-editor.org/rfc/rfc9111)
- ETag + If-None-Match → 304; ETag + If-Match → оптимистичная блокировка (412)

### 2.6 CORS (если API вызывается из браузера)
- 📘 [MDN: CORS](https://developer.mozilla.org/en-US/docs/Web/HTTP/Guides/CORS): preflight, `Access-Control-Allow-*`

🧪 Практика на [httpbin.org](https://httpbin.org/): отправьте запросы всеми методами, посмотрите заголовки, получите 304 через ETag, вызовите редирект и `/status/429`.
✅ Почему PUT идемпотентен, а POST нет? Когда 401, а когда 403? Чем 400 отличается от 422? Что произойдёт при повторе `DELETE /orders/42`?

---

## Этап 3. Потребление API: curl, Postman, код
*~1 неделя*

### 3.1 curl
- 📘 [Everything curl](https://everything.curl.dev/) (бесплатная книга от автора curl), главы «HTTP with curl»
- Ключи: `-X`, `-H`, `-d`, `--json`, `-i`, `-v`, `-u`, `-o`, `-L`
- 🛠 [HTTPie](https://httpie.io/docs/cli): более читаемая альтернатива

### 3.2 Postman
- 📘 [Postman API Fundamentals Student Expert](https://academy.postman.com/postman-api-fundamentals-student-expert-certification-1): пройти полностью и получить бейдж
- 📄 [Postman Learning Center](https://learning.postman.com/docs/introduction/overview/): collections, environments, variables, pre-request и test scripts
- Альтернативы без облака: [Bruno](https://www.usebruno.com/), [Insomnia](https://insomnia.rest/), VS Code REST Client

### 3.3 Вызов API из кода
- Python: 📄 [Requests: Quickstart](https://requests.readthedocs.io/en/latest/user/quickstart/) или [HTTPX](https://www.python-httpx.org/)
- C#: 📄 [Make HTTP requests with HttpClient](https://learn.microsoft.com/en-us/dotnet/fundamentals/networking/http/httpclient)
- PowerShell: `Invoke-RestMethod` — 📄 [docs](https://learn.microsoft.com/en-us/powershell/module/microsoft.powershell.utility/invoke-restmethod)
- Обработка ошибок, таймауты, retry с exponential backoff (учитывая `Retry-After`)

### 3.4 Чтение чужой документации
- Учебные API: [JSONPlaceholder](https://jsonplaceholder.typicode.com/), [Swagger Petstore v3](https://petstore3.swagger.io/)
- Публичные API хорошего качества для изучения: [GitHub REST API](https://docs.github.com/en/rest), [Stripe API](https://docs.stripe.com/api)

🧪 Через GitHub REST API: получите свои репозитории с пагинацией (заголовок `Link`), создайте issue с токеном, обработайте 404 и 403 (rate limit).
✅ Напишите скрипт, который выгружает все страницы ответа и корректно ведёт себя при 429.


### 3.5 Лабораторная для Java-трека: первый REST-эндпоинт на Spring Boot

*~1–2 часа. Если вы уже уверенно пишете контроллеры и тесты с `MockMvc`, переходите к этапу 4.*

1. Через [Spring Initializr](https://start.spring.io/) создайте и запустите проект Spring Boot с поддержкой Spring MVC и тестирования.
2. Добавьте `@RestController` с маршрутом `GET /books/{id}`. Храните одну тестовую книгу в памяти. Для существующего ID верните `200 OK` и JSON с полями `id` и `title`, для отсутствующего — `404 Not Found`.
3. Проверьте ответы через `curl -i http://localhost:8080/books/1` и `curl -i http://localhost:8080/books/999`, если тестовая книга имеет ID `1`. Сравните статусы, заголовки и тело ответа.
4. Напишите два теста с `@WebMvcTest` и `MockMvc`. Для существующей книги проверьте статус `200` и поля JSON, для отсутствующей — статус `404`. Сверяйте импорты с [документацией по тестированию вашей версии Spring Boot](https://docs.spring.io/spring-boot/reference/testing/spring-boot-applications.html).

✅ Оба теста проходят, и вы можете объяснить, как ID из URL попадает в контроллер и от чего зависит код ответа. Далее спроектируйте контракт «Библиотеки» на этапах 4–5 и реализуйте его на этапе 6.

---

## Этап 4. Основы дизайна REST API
*~2 недели*

### 4.1 От требований к операциям
- 📗 L гл. 2 «Identifying API capabilities» · H гл. 2–6 (ADDR: job stories, digital capabilities, API profiles)
- Consumer-first: проектировать от задач клиента, а не от схемы БД

### 4.2 Ресурсы, URI и именование
- 📗 L гл. 3–4 · G гл. 3 (naming), гл. 4 (resource hierarchy)
- 📄 [Azure: RESTful web API design](https://learn.microsoft.com/en-us/azure/architecture/best-practices/api-design)
- 📄 [Zalando: REST Basics — URLs](https://opensource.zalando.com/restful-api-guidelines/#urls)
- Правила: существительные во множественном числе, вложенность не глубже 2 уровней, kebab-case или snake_case — главное, единообразно

### 4.3 Моделирование данных
- 📗 L гл. 5 «Modeling data», гл. 8 «User-friendly, interoperable data» · G гл. 5 (data types)
- Форматы дат ([RFC 3339](https://www.rfc-editor.org/rfc/rfc3339)), денег, enum, null vs отсутствие поля, ID (строки, не числа)

### 4.4 Операции и потоки
- 📗 L гл. 9–10 (operations и operation flows) · G гл. 7 (standard methods), гл. 9 (custom methods)
- CRUD → HTTP; когда нужен custom action (`POST /orders/42:cancel` или `POST /orders/42/cancellation`)

### 4.5 Ошибки
- 📄 [RFC 9457: Problem Details](https://www.rfc-editor.org/rfc/rfc9457): `type`, `title`, `status`, `detail`, `instance` + расширения
- 📄 [Microsoft guidelines: errors](https://github.com/microsoft/api-guidelines/blob/vNext/azure/Guidelines.md#handling-errors)
- 📗 L гл. 9

### 4.6 Коллекции: пагинация, фильтрация, сортировка (базово)
- 📗 G гл. 21–22 (pagination, filtering)
- Offset vs cursor (page token); `Link` header ([RFC 8288](https://www.rfc-editor.org/rfc/rfc8288))

🧪 Спроектируйте на бумаге API «Библиотека» (книги, авторы, читатели, выдачи): список ресурсов, URI, методы, коды, примеры JSON, формат ошибок.
✅ Сравните своё решение с правилами Zalando: сколько MUST-правил вы нарушили?

---

## Этап 5. Контракт: OpenAPI и JSON Schema
*~1–2 недели*

### 5.1 OpenAPI с нуля
- 📘 [OpenAPI Initiative: Learn](https://learn.openapis.org/): официальный tutorial
- 📗 L гл. 6 «Describing HTTP operations with OpenAPI», гл. 7 «Describing data with JSON Schema in OpenAPI»
- 🛠 [Swagger Editor](https://editor.swagger.io/) · VS Code + расширение OpenAPI

### 5.2 JSON Schema
- 📘 [JSON Schema: Getting started step-by-step](https://json-schema.org/learn/getting-started-step-by-step)
- `type`, `required`, `properties`, `enum`, `format`, `oneOf` / `anyOf` / `allOf`, `$ref`

### 5.3 Спецификация и новое в 3.2
- 📄 [OpenAPI Specification v3.2.0](https://spec.openapis.org/oas/v3.2)
- В 3.2 появились иерархические теги, streaming-медиатипы (SSE, JSON Lines), метод QUERY, новые OAuth-flows. Версия обратно совместима с 3.1.
- 📄 [Arazzo Specification](https://spec.openapis.org/arazzo/latest.html): описание последовательностей вызовов (workflows)

### 5.4 Design-first vs code-first
- 📗 H гл. 2 (API design-first) · L гл. 17 «Optimizing an OpenAPI document»
- 🛠 Документация: [Redocly](https://redocly.com/docs/cli/), [Swagger UI](https://swagger.io/tools/swagger-ui/), [Scalar](https://scalar.com/)
- 🛠 Mock-сервер по контракту: [Prism](https://github.com/stoplightio/prism)

🧪 Опишите API «Библиотека» из этапа 4 в OpenAPI 3.1/3.2, поднимите mock через Prism и вызовите его из Postman (импорт OpenAPI → collection).
✅ Контракт проходит валидацию и рендерится в Redoc или Swagger UI; mock возвращает примеры.

---

## Этап 6. Реализация своего API
*~2 недели. Выберите один трек*

### 6.1 Трек Python: FastAPI
- 📘 [FastAPI Tutorial — User Guide](https://fastapi.tiangolo.com/tutorial/): path и query параметры, body (Pydantic), response model, status codes, errors, dependencies, security
- 📘 [FastAPI: SQL Databases](https://fastapi.tiangolo.com/tutorial/sql-databases/)

### 6.2 Трек .NET: ASP.NET Core
- 📘 [Learn: Create a web API with ASP.NET Core controllers](https://learn.microsoft.com/en-us/training/modules/build-web-api-aspnet-core/)
- 📘 [Tutorial: Minimal API](https://learn.microsoft.com/en-us/aspnet/core/tutorials/min-web-api)
- 📄 [Problem Details в ASP.NET Core](https://learn.microsoft.com/en-us/aspnet/core/fundamentals/error-handling-api)
- 📄 [OpenAPI в ASP.NET Core](https://learn.microsoft.com/en-us/aspnet/core/fundamentals/openapi/overview)

### 6.3 Трек JavaScript (альтернатива): Node.js + Express или Fastify
- 📘 [Express: Getting started](https://expressjs.com/en/starter/installing.html) · [Fastify](https://fastify.dev/docs/latest/Guides/Getting-Started/)

### 6.4 Трек Java: Spring Boot и Spring MVC

- 📗 **Sharma, гл. 3–4.** Возьмите OpenAPI-контракт «Библиотеки» из этапа 5 и реализуйте по нему маршруты и бизнес-логику. Используйте `@RestController`, DTO запросов и ответов, Bean Validation и один способ доступа к данным через Spring Data.
- 📗 **Cosmina и соавторы, выборочно.** В главе *Spring MVC* разберите маршрутизацию и обработку запросов. Главу *Spring REST Support* читайте параллельно с реализацией эндпоинтов. К главам по валидации, транзакциям и Spring Data обращайтесь по мере работы.
- 📄 [Ошибки Spring MVC](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-ann-rest-exceptions.html). Используйте `ProblemDetail` и `@RestControllerAdvice` для формата ошибок, заданного в контракте.
- Примеры Sharma рассчитаны на Spring 6 и Boot 3. Для Boot 4 сверяйте настройки и зависимости с документацией выбранной версии. Проверьте, какую версию OpenAPI поддерживают генератор документации и инструменты проверки контракта.

### 6.5 Общие темы реализации
- Валидация входных данных по схеме, маппинг ошибок в RFC 9457
- ETag и условные запросы, `201 Created` + `Location`
- Пагинация на стороне сервера
- 📄 [Azure: Web API implementation](https://learn.microsoft.com/en-us/azure/architecture/best-practices/api-implementation)
- 📗 S гл. 5 (реализация REST API на примере)

🧪 Реализуйте API «Библиотека» по своему контракту из этапа 5: CRUD, пагинация, фильтр, ошибки RFC 9457, ETag/If-Match. Сравните автогенерированный OpenAPI со своим design-first контрактом.
✅ Каждый эндпоинт возвращает правильные коды; повторный PUT не меняет состояние; конкурентное обновление с устаревшим ETag даёт 412.

---

## Этап 7. Аутентификация и авторизация
*~1–2 недели*

### 7.1 Базовые схемы
- 📘 [MDN: HTTP authentication](https://developer.mozilla.org/en-US/docs/Web/HTTP/Guides/Authentication): Basic, Bearer
- API keys: где хранить, ротация, почему ключ — не идентичность пользователя
- 📗 L гл. 12 «Designing a secure API»

### 7.2 OAuth 2.0 / 2.1
- 📄 [oauth.net/2](https://oauth.net/2/): обзор гранта и терминов
- 📄 [OAuth 2.1 (draft)](https://oauth.net/2.1/): Authorization Code + **PKCE** для всех клиентов; implicit и password grant удалены
- 📄 [RFC 9700: OAuth 2.0 Security Best Current Practice](https://www.rfc-editor.org/rfc/rfc9700)
- 📄 [RFC 7636: PKCE](https://www.rfc-editor.org/rfc/rfc7636)
- Потоки: Authorization Code + PKCE (пользователь), Client Credentials (сервис ↔ сервис), Device Code

### 7.3 Токены и OpenID Connect
- 📄 [RFC 7519: JWT](https://www.rfc-editor.org/rfc/rfc7519) · 🛠 [jwt.io debugger](https://jwt.io/)
- 📄 [OpenID Connect: How it works](https://openid.net/developers/how-connect-works/)
- Проверка JWT: подпись, `iss`, `aud`, `exp`, `nbf`; scopes vs roles

### 7.4 На практике в Microsoft-стеке
- 📄 [Microsoft identity platform](https://learn.microsoft.com/en-us/entra/identity-platform/)
- 📄 [Protected web API: overview](https://learn.microsoft.com/en-us/entra/identity-platform/scenario-protected-web-api-overview)

### 7.5 На практике в Java-треке

- 📗 **Sharma, гл. 6.** После разделов 7.2–7.3 настройте «Библиотеку» как OAuth 2.0 Resource Server. Используйте access token от выбранного сервера авторизации. Настройте проверку JWT и доступ по scope, роли и владельцу записи.
- 📗 **Spilca, выборочно.** Используйте разделы про архитектуру Spring Security, авторизацию запросов и методов и OAuth 2.0 Resource Server, когда настраиваете `SecurityFilterChain` и правила доступа.

### 7.6 Общая практика

🧪 Защитите API «Библиотека»: client credentials для сервисного клиента и authorization code + PKCE для пользователя (Entra ID или локальный [Keycloak](https://www.keycloak.org/getting-started/getting-started-docker)). Сделайте авторизацию по scope и роли и проверку владельца ресурса.
✅ Запрос без токена → 401 с `WWW-Authenticate`; с токеном без нужного scope → 403; чужая книга недоступна (это защита от BOLA).

---

## Этап 8. Продвинутые паттерны дизайна
*~2 недели. Основной источник: Geewax + Google AIP*

### 8.1 Частичные обновления и field masks
- 📗 G гл. 8 (partial updates and retrievals) · 📄 [AIP-134: Update](https://google.aip.dev/134) · [AIP-161: Field masks](https://google.aip.dev/161)

### 8.2 Идемпотентность и повторы
- 📗 G гл. 26 (request deduplication), гл. 29 (request retrial)
- 📄 [IETF draft: Idempotency-Key header](https://datatracker.ietf.org/doc/draft-ietf-httpapi-idempotency-key-header/)
- 📄 [Stripe: Idempotent requests](https://docs.stripe.com/api/idempotent_requests): эталонная реализация

### 8.3 Long-running operations (асинхронные операции)
- 📗 G гл. 10 (LRO), гл. 11 (rerunnable jobs)
- 📄 [Azure guidelines: Long-running operations](https://github.com/microsoft/api-guidelines/blob/vNext/azure/ConsiderationsForServiceDesign.md#long-running-operations) · [AIP-151](https://google.aip.dev/151)
- Паттерн: `202 Accepted` + `Operation-Location` / `Location` + polling + `Retry-After`

### 8.4 Коллекции: продвинуто
- 📗 G гл. 18 (batch), гл. 19 (criteria-based deletion), гл. 21–23 (pagination, filtering, import/export)
- 📄 [AIP-158: Pagination](https://google.aip.dev/158) · [AIP-160: Filtering](https://google.aip.dev/160)

### 8.5 Связи между ресурсами
- 📗 G гл. 12–16 (singleton sub-resources, cross-references, association resources, polymorphism)

### 8.6 Конкурентность и ревизии
- 📗 G гл. 28 (resource revisions) · 📄 [RFC 9110 §13: Conditional requests](https://www.rfc-editor.org/rfc/rfc9110#section-13)
- Optimistic concurrency через ETag / If-Match

### 8.7 Soft delete, валидация, rate limiting
- 📗 G гл. 25 (soft deletion), гл. 27 (request validation, `validate_only`)
- 📄 [IETF draft: RateLimit header fields](https://datatracker.ietf.org/doc/draft-ietf-httpapi-ratelimit-headers/) + [429 (RFC 6585)](https://www.rfc-editor.org/rfc/rfc6585)

### 8.8 Hypermedia (HATEOAS), если нужно
- 📗 Richardson & Amundsen, *RESTful Web APIs* (медиатипы HAL, Siren, JSON:API)
- 📄 [JSON:API specification](https://jsonapi.org/format/) · [HAL](https://datatracker.ietf.org/doc/html/draft-kelly-json-hal)

### 8.9 Эффективность
- 📗 L гл. 13 «Designing an efficient API»: кэширование, сжатие, «болтливость» API, размер ответов

🧪 Добавьте в «Библиотеку»: Idempotency-Key для `POST /loans`, асинхронный `POST /reports` (202 + operation polling), cursor-пагинацию, `PATCH` с JSON Merge Patch, rate limiting с 429 и `Retry-After`.
✅ Двойная отправка одного POST с тем же ключом создаёт одну запись; клиент корректно опрашивает операцию до завершения.

---

## Этап 9. Тестирование API
*~1–2 недели*

### 9.1 Функциональные тесты
- 📘 [Postman: Writing tests](https://learning.postman.com/docs/tests-and-scripts/write-scripts/test-scripts/) · [Newman (CLI/CI)](https://learning.postman.com/docs/collections/using-newman-cli/command-line-integration-with-newman/)
- Тесты в коде: pytest + HTTPX / [FastAPI TestClient](https://fastapi.tiangolo.com/tutorial/testing/) или [ASP.NET integration tests](https://learn.microsoft.com/en-us/aspnet/core/test/integration-tests)
- Для Java-трека: 📗 **Sharma, гл. 8**, и разделы **Spilca** о тестировании Spring Security. Покройте статусы, заголовки и ошибки MVC через `@WebMvcTest` + `MockMvc`, проверьте правила доступа из этапа 7. Для проверки взаимодействия с БД добавьте интеграционные тесты через `@SpringBootTest` с PostgreSQL в Testcontainers. [Тестирование Spring Boot](https://docs.spring.io/spring-boot/reference/testing/spring-boot-applications.html) · [Testcontainers](https://docs.spring.io/spring-boot/reference/testing/testcontainers.html)
- 📗 H гл. 12 «API Testing Strategies»

### 9.2 Контракт и линтинг
- 🛠 [Spectral](https://github.com/stoplightio/spectral): линтинг OpenAPI по правилам (в том числе готовые rulesets OWASP)
- 📗 L гл. 18 «Automating API design guidelines»
- 🛠 [Schemathesis](https://schemathesis.readthedocs.io/): property-based и fuzz-тесты по OpenAPI
- 🛠 [Pact](https://docs.pact.io/): consumer-driven contract testing

### 9.3 Нагрузочное тестирование
- 🛠 [Grafana k6](https://grafana.com/docs/k6/latest/): сценарии, пороги (thresholds), p95/p99

🧪 Настройте CI (GitHub Actions): Spectral → unit/integration → Schemathesis → Newman. Отдельно прогоните k6 на 100 VU.
✅ Schemathesis не находит 500-х ошибок; сборка падает при нарушении правил стайлгайда.

---

## Этап 10. Безопасность API (OWASP)
*~2 недели*

### 10.1 OWASP API Security Top 10 — 2023
- 📄 [OWASP API Security Top 10 2023](https://owasp.org/API-Security/editions/2023/en/0x11-t10/):
  - API1 Broken Object Level Authorization (BOLA)
  - API2 Broken Authentication
  - API3 Broken Object Property Level Authorization (объединяет excessive data exposure и mass assignment)
  - API4 Unrestricted Resource Consumption
  - API5 Broken Function Level Authorization
  - API6 Unrestricted Access to Sensitive Business Flows
  - API7 Server Side Request Forgery
  - API8 Security Misconfiguration
  - API9 Improper Inventory Management
  - API10 Unsafe Consumption of APIs
- 📄 [OWASP REST Security Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/REST_Security_Cheat_Sheet.html)

### 10.2 Взгляд атакующего
- 📘 [APIsec University](https://www.apisecuniversity.com/): бесплатные курсы (API Security Fundamentals, API Penetration Testing)
- 📗 Corey Ball, *Hacking APIs*
- 🧪 [OWASP crAPI](https://github.com/OWASP/crAPI): запустить в Docker и найти уязвимости из Top 10
- 🛠 [OWASP ZAP](https://www.zaproxy.org/) · Burp Suite Community

### 10.3 Взгляд защитника
- 📗 Neil Madden, *API Security in Action* · L гл. 12
- TLS, секреты, валидация входа, allow-list полей в ответах, rate limits, аудит-логи, CORS, заголовки безопасности

🧪 Пройдите crAPI. Затем проведите аудит своей «Библиотеки» по всем 10 пунктам и закройте найденное.
✅ Для каждого пункта Top 10 у вас есть пример атаки и пример защиты в своём коде.

---

## Этап 11. Эволюция, версионирование, governance
*~1 неделя*

### 11.1 Изменения без поломок
- 📗 L гл. 15 «Modifying an API» · G гл. 24 «Versioning and compatibility»
- Breaking vs non-breaking changes; правило «tolerant reader»
- 📄 [Zalando: Compatibility](https://opensource.zalando.com/restful-api-guidelines/#compatibility)
- 🛠 [oasdiff](https://github.com/oasdiff/oasdiff): автоматическое обнаружение breaking changes между версиями OpenAPI

### 11.2 Стратегии версионирования
- В URL (`/v1`), в query (`?api-version=2024-01-01`, так делает Azure), в заголовке, через медиатип
- 📄 [Azure guidelines: Versioning](https://github.com/microsoft/api-guidelines/blob/vNext/azure/Guidelines.md#versioning)
- Deprecation: 📄 [RFC 8594: Sunset header](https://www.rfc-editor.org/rfc/rfc8594) · [RFC 9745: Deprecation header](https://www.rfc-editor.org/rfc/rfc9745)

### 11.3 Процесс дизайна и governance
- 📗 H (весь процесс ADDR; гл. 13–15 о документации, управлении и защите) · L гл. 16, 18–19
- Стайлгайд компании (взять за основу Zalando или Microsoft), design review, линтинг в CI, каталог API
- 📗 L гл. 14 «Adapting the API design to the context»

### 11.4 Документация и developer experience
- 📗 H гл. 11 «Improving the Developer Experience», гл. 13 (документация)
- 📗 Jin, Sahni, Shevat, *Designing Web APIs* (опыт Slack и Stripe)
- SDK-генерация: 🛠 [OpenAPI Generator](https://openapi-generator.tech/) · [Kiota (Microsoft)](https://learn.microsoft.com/en-us/openapi/kiota/overview)

🧪 Выпустите `v2` «Библиотеки» с одним breaking change. Запустите oasdiff, добавьте заголовки Deprecation и Sunset для `v1`, сгенерируйте SDK через Kiota или OpenAPI Generator.

---

## Этап 12. Эксплуатация: gateway, производительность, наблюдаемость
*~1–2 недели*

### 12.1 API gateway
- 📗 Gough, Bryant, Auburn, *Mastering API Architecture* (gateway, service mesh)
- 📘 [Learn: Explore API Management](https://learn.microsoft.com/en-us/training/modules/explore-api-management/)
- 📄 [Azure API Management documentation](https://learn.microsoft.com/en-us/azure/api-management/): products, subscriptions, policies (rate-limit, validate-jwt, caching), версии и ревизии

### 12.2 Наблюдаемость
- 📄 [OpenTelemetry docs](https://opentelemetry.io/docs/): traces, metrics, logs; propagation заголовков `traceparent` ([W3C Trace Context](https://www.w3.org/TR/trace-context/))
- Correlation ID, структурированные логи, RED-метрики (Rate, Errors, Duration), SLO

### 12.3 Производительность и надёжность
- Кэширование на уровне gateway и CDN, сжатие, connection pooling
- Паттерны устойчивости на клиенте: retry + backoff + jitter, circuit breaker, timeout
- 📄 [Azure: Retry pattern](https://learn.microsoft.com/en-us/azure/architecture/patterns/retry) · [Circuit Breaker](https://learn.microsoft.com/en-us/azure/architecture/patterns/circuit-breaker) · [Rate Limiting](https://learn.microsoft.com/en-us/azure/architecture/patterns/rate-limiting-pattern)

### 12.4 Webhooks (обратные вызовы)
- 📄 [Standard Webhooks](https://www.standardwebhooks.com/): подпись, повторы, идемпотентность
- 📄 OpenAPI: `webhooks` и `callbacks` объекты

🧪 Опубликуйте «Библиотеку» за API Management (Consumption tier) или open-source gateway ([Kong](https://docs.konghq.com/gateway/latest/get-started/)). Добавьте политики rate-limit и validate-jwt, трассировку OpenTelemetry и webhook «книга возвращена» с HMAC-подписью.

---

## Этап 13. За пределами REST: выбор стиля API
*~1 неделя*

- 📗 S (вся книга: REST, GraphQL, gRPC, webhooks, WebSocket, messaging, их trade-offs) · H гл. 8–9 (RPC, query-based и async API)
- **GraphQL:** 📘 [graphql.org/learn](https://graphql.org/learn/)
- **gRPC:** 📘 [grpc.io: Introduction](https://grpc.io/docs/what-is-grpc/introduction/)
- **Async / event-driven:** 📄 [AsyncAPI docs](https://www.asyncapi.com/docs)
- **Server-Sent Events / streaming:** 📘 [MDN: Server-sent events](https://developer.mozilla.org/en-US/docs/Web/API/Server-sent_events)
- ✅ Для трёх сценариев (публичное API для партнёров, межсервисное взаимодействие с низкой задержкой, мобильный клиент с разными экранами) обоснуйте выбор стиля.

---

## Этап 14. Capstone-проект
*~2 недели*

Спроектируйте и реализуйте API для домена на выбор (бронирование, склад, IoT-телеметрия) **по полному циклу**:

1. **Align/Define:** job stories, список capabilities, API profile (📗 H)
2. **Design:** OpenAPI 3.2 design-first, стайлгайд на базе Zalando, Spectral-линтинг (📗 L)
3. **Mock:** Prism; получить обратную связь от «потребителя» (коллега или сами через Postman)
4. **Implement:** FastAPI, ASP.NET Core или Spring Boot; RFC 9457, ETag, пагинация, Idempotency-Key, LRO
5. **Secure:** OAuth 2.x (client credentials + auth code с PKCE), проверка по OWASP Top 10
6. **Test:** unit + contract (Schemathesis) + Newman + k6 в CI
7. **Operate:** gateway (APIM или Kong), OpenTelemetry, rate limits
8. **Evolve:** выпустить v2 с breaking change, Deprecation и Sunset, oasdiff в CI
9. **Docs/DX:** Redoc/Scalar-портал, сгенерированный SDK, getting-started guide

Результат — публичный GitHub-репозиторий, который годится как портфолио.

---

# Часть C. Расписание и чек-лист

Ориентир: **~16–20 недель по 6–8 часов в неделю**. Потребителю API (тестировщику или админу) достаточно этапов 0–3, 5, 7, 9 и 10: это примерно 8 недель.

| Неделя | Этап | Ключевой результат |
|---|---|---|
| 1 | 0. Пререквизиты | JSON, YAML, CLI, один язык |
| 2 | 1. API и REST | Fielding гл. 5, RMM, L гл. 1–3 |
| 3–4 | 2. HTTP | Методы, коды, кэш, httpbin-практика |
| 5 | 3. Потребление | Postman Student Expert, скрипты |
| 6–7 | 4. Основы дизайна | Дизайн «Библиотеки» на бумаге |
| 8 | 5. OpenAPI | Контракт + mock |
| 9–10 | 6. Реализация | Работающий API. В Java-треке — Sharma, гл. 3–4, и Cosmina выборочно |
| 11 | 7. AuthN/AuthZ | OAuth + JWT. В Java-треке — Sharma, гл. 6, и Spilca по настройке защиты |
| 12–13 | 8. Паттерны | Идемпотентность, LRO, пагинация |
| 14 | 9. Тестирование | CI-пайплайн. В Java-треке — Sharma, гл. 8, и тесты защиты по Spilca |
| 15–16 | 10. Безопасность | crAPI + аудит своего API |
| 17 | 11. Эволюция | v2, oasdiff, SDK |
| 18 | 12. Эксплуатация | Gateway + наблюдаемость |
| 19 | 13. Другие стили | Обоснованный выбор стиля |
| 20+ | 14. Capstone | Портфолио-проект |

### Чек-лист компетенций
- [ ] Читаю сырой HTTP-обмен и объясняю каждый заголовок
- [ ] Знаю свойства safe и idempotent для всех методов и выбираю правильный код ответа
- [ ] Свободно работаю с curl, Postman (collections, environments, tests) и HTTP-клиентом в коде
- [ ] Проектирую ресурсы и URI по стайлгайду, пишу OpenAPI 3.x без генератора
- [ ] Реализую API с RFC 9457, ETag/If-Match, пагинацией и валидацией
- [ ] Объясняю и настраиваю OAuth 2 (auth code + PKCE, client credentials), проверяю JWT
- [ ] Применяю Idempotency-Key, LRO (202 + polling), rate limiting
- [ ] Автоматизирую тесты: линтинг, контракт, fuzz, нагрузку
- [ ] Знаю OWASP API Top 10 2023 и нахожу BOLA и mass assignment в чужом API
- [ ] Выпускаю новую версию без поломки клиентов, с deprecation-политикой
- [ ] Публикую API за gateway с политиками и трассировкой
- [ ] Обоснованно выбираю между REST, GraphQL, gRPC и async

---

# Приложение A. REST API в Azure (связка с AZ-104)

Всё в Azure — это REST API (Azure Resource Manager). Портал, CLI, PowerShell, Bicep и SDK под капотом вызывают одни и те же эндпоинты `https://management.azure.com/...`. Поэтому навыки из этого плана напрямую помогают в администрировании.

- 📄 [Azure REST API reference](https://learn.microsoft.com/en-us/rest/api/azure/): структура запросов, `api-version`, аутентификация
- 📄 [`az rest`](https://learn.microsoft.com/en-us/cli/azure/reference-index#az-rest): вызов любого ARM-эндпоинта с готовым токеном
- 📄 [Microsoft Graph REST API](https://learn.microsoft.com/en-us/graph/use-the-api) + 🛠 [Graph Explorer](https://developer.microsoft.com/en-us/graph/graph-explorer): Entra ID (пользователи, группы)
- 📄 [ARM: Async operations (LRO в Azure)](https://learn.microsoft.com/en-us/azure/azure-resource-manager/management/async-operations): живой пример паттерна из этапа 8.3
- 📄 [ARM throttling (429, rate limits)](https://learn.microsoft.com/en-us/azure/azure-resource-manager/management/request-limits-and-throttling)
- 📄 [Azure API Management](https://learn.microsoft.com/en-us/azure/api-management/) — этап 12

🧪 Практика:
1. `az rest --method get --url "https://management.azure.com/subscriptions/{id}/resourcegroups?api-version=2021-04-01"`
2. Создайте resource group через `PUT` и удалите через `DELETE`, отследив LRO по заголовку `Location` / `Azure-AsyncOperation`.
3. В Postman получите токен через client credentials (service principal) и вызовите ARM и Graph.

---

# Приложение B. Сводный список ссылок

### Стандарты
- RFC 9110 HTTP Semantics: https://www.rfc-editor.org/rfc/rfc9110
- RFC 9111 HTTP Caching: https://www.rfc-editor.org/rfc/rfc9111
- RFC 9457 Problem Details: https://www.rfc-editor.org/rfc/rfc9457
- RFC 8288 Web Linking: https://www.rfc-editor.org/rfc/rfc8288
- RFC 5789 PATCH / RFC 7396 Merge Patch / RFC 6902 JSON Patch: https://www.rfc-editor.org/rfc/rfc5789 · https://www.rfc-editor.org/rfc/rfc7396 · https://www.rfc-editor.org/rfc/rfc6902
- OpenAPI 3.2: https://spec.openapis.org/oas/v3.2
- JSON Schema: https://json-schema.org/
- OAuth 2.0 / 2.1 / BCP: https://oauth.net/2/ · https://oauth.net/2.1/ · https://www.rfc-editor.org/rfc/rfc9700
- JWT: https://www.rfc-editor.org/rfc/rfc7519
- Idempotency-Key draft: https://datatracker.ietf.org/doc/draft-ietf-httpapi-idempotency-key-header/
- RateLimit headers draft: https://datatracker.ietf.org/doc/draft-ietf-httpapi-ratelimit-headers/
- OWASP API Security Top 10 2023: https://owasp.org/API-Security/editions/2023/en/0x11-t10/
- Fielding, гл. 5: https://ics.uci.edu/~fielding/pubs/dissertation/rest_arch_style.htm

### Гайдлайны
- Microsoft: https://github.com/microsoft/api-guidelines
- Google AIP: https://google.aip.dev/
- Zalando: https://opensource.zalando.com/restful-api-guidelines/
- API Stylebook: http://apistylebook.com/
- Azure API design best practices: https://learn.microsoft.com/en-us/azure/architecture/best-practices/api-design

### Курсы и учебники
- Postman Academy: https://academy.postman.com
- MDN HTTP: https://developer.mozilla.org/en-US/docs/Web/HTTP
- Everything curl: https://everything.curl.dev/
- OpenAPI Learn: https://learn.openapis.org/
- FastAPI: https://fastapi.tiangolo.com/tutorial/
- ASP.NET Core Web API: https://learn.microsoft.com/en-us/training/modules/build-web-api-aspnet-core/
- APIsec University: https://www.apisecuniversity.com/

### Книги
- Lauret, The Design of Web APIs 2e: https://manning.com/books/the-design-of-web-apis-second-edition
- Geewax, API Design Patterns: https://www.manning.com/books/api-design-patterns
- Dynowski & Dulak, Learning API Styles: https://www.oreilly.com/library/view/-/9781098153984/
- Higginbotham, Principles of Web API Design: https://www.oreilly.com/library/view/-/9780137355754/
- Jarzyna & Amzani, RESTful API Design Patterns and Best Practices: https://www.oreilly.com/library/view/restful-api-design/9781835885284/
- Sharma, Modern API Development with Spring 6 and Spring Boot 3, 2nd ed.: https://www.oreilly.com/library/view/modern-api-development/9781804613276/B19349_TOC_ePub.xhtml
- Cosmina и соавторы, Pro Spring 6: https://link.springer.com/book/10.1007/978-1-4842-8640-1
- Spilca, Spring Security in Action, 2nd ed.: https://www.manning.com/books/spring-security-in-action-second-edition

### Инструменты
- Postman · Bruno · Insomnia · HTTPie · jq
- Swagger Editor: https://editor.swagger.io/ · Redocly: https://redocly.com/docs/cli/ · Prism: https://github.com/stoplightio/prism
- Spectral: https://github.com/stoplightio/spectral · Schemathesis: https://schemathesis.readthedocs.io/ · Pact: https://docs.pact.io/ · k6: https://grafana.com/docs/k6/latest/
- oasdiff: https://github.com/oasdiff/oasdiff · OpenAPI Generator: https://openapi-generator.tech/ · Kiota: https://learn.microsoft.com/en-us/openapi/kiota/overview
- OWASP crAPI: https://github.com/OWASP/crAPI · OWASP ZAP: https://www.zaproxy.org/
- OpenTelemetry: https://opentelemetry.io/docs/

### Учебные API
- httpbin: https://httpbin.org/ · JSONPlaceholder: https://jsonplaceholder.typicode.com/ · Swagger Petstore v3: https://petstore3.swagger.io/
- GitHub REST API: https://docs.github.com/en/rest · Stripe API: https://docs.stripe.com/api
