# REST API — учебный план

## 1. Основной маршрут

### 1.1 API и контракт

- Основное чтение о веб-API и его потребителях — [Lauret, гл. 1](https://www.manning.com/preview/the-design-of-web-apis-second-edition/chapter-1)
- Дополнительно, раздел «What Is an API?»: интерфейс между программами, правила, которые знают обе стороны — [Learning API Styles, гл. 1](https://www.oreilly.com/library/view/learning-api-styles/9781098153984/ch01.html)

### 1.2 HTTP-запрос и ответ

- Структура запроса и ответа: метод, путь, заголовки, код ответа, тело — [MDN: HTTP messages](https://developer.mozilla.org/en-US/docs/Web/HTTP/Guides/Messages)

### 1.3 Ресурсы и REST

- Вводная часть о REST и HTTP: ресурс, его идентификатор, представление — [Lauret, гл. 3](https://www.manning.com/preview/the-design-of-web-apis-second-edition/chapter-3)

### 1.4 Методы, статусы и повторы

- Таблица методов: GET, POST, PUT, PATCH, DELETE — безопасность (safe) и идемпотентность — [MDN: HTTP request methods](https://developer.mozilla.org/en-US/docs/Web/HTTP/Reference/Methods)
- Описания кодов 200, 201, 204, 404, 409 — [MDN: HTTP response status codes](https://developer.mozilla.org/en-US/docs/Web/HTTP/Reference/Status)

### 1.5 Использование существующего API

- Параметр поиска q и данные, которые возвращает поиск — [Open Library: Search API](https://openlibrary.org/dev/docs/api/search)
- Операция получения произведения по идентификатору — [Open Library: интерактивная документация](https://openlibrary.org/docs)

### 1.6 Проектирование своего API

- Выявление возможностей API из задач потребителя — [Lauret, гл. 2](https://www.manning.com/preview/the-design-of-web-apis-second-edition/chapter-2)
- Как сценарии переходят в операции, ресурсы и HTTP-ответы — [Lauret, гл. 3](https://www.manning.com/preview/the-design-of-web-apis-second-edition/chapter-3)
- Свойства ресурса, типы и обязательность — [Lauret, гл. 5, § 5.2–5.3](https://www.manning.com/preview/the-design-of-web-apis-second-edition/chapter-5)

### 1.7 Формальный контракт с OpenAPI

- Описание пути, операции, параметров, тела запроса и ответов — [OpenAPI Initiative: Paths and Operations](https://learn.openapis.org/specification/paths.html)
- Запуск mock-сервера по контракту — [Prism: Getting Started](https://github.com/stoplightio/prism#getting-started)
- Объекты и обязательные поля в JSON Schema — [Lauret, гл. 7, § 7.4](https://www.manning.com/preview/the-design-of-web-apis-second-edition/chapter-7)

### 1.8 Реализация и проверка

- Контроллер @RestController на Spring — [Spring: Building a RESTful Web Service](https://spring.io/guides/gs/rest-service/)
- Тест контроллера с MockMvc — [Spring: Testing the Web Layer](https://spring.io/guides/gs/testing-web/)

## 2. Углубление

### 2.1 Модель данных

- Разделы 5.4 и 5.5: полная, краткая и минимальная модели, модели создания, замены и изменения; полнота модели и обработка бизнес-ошибок — [Lauret, гл. 5](https://www.manning.com/preview/the-design-of-web-apis-second-edition/chapter-5)

### 2.2 Данные в контракте: JSON Schema

- Разделы 7.5–7.7: данные входов и выходов операций, параметры и заголовки ответа, ссылки на модели — [Lauret, гл. 7](https://www.manning.com/preview/the-design-of-web-apis-second-edition/chapter-7)

### 2.3 Формат ошибок

- Раздел 3: члены объекта ошибки type, status, title, detail, instance и расширения — [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457#section-3)
- Ошибки в этом формате на Spring: ProblemDetail — [Spring: Error Responses](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-ann-rest-exceptions.html)

### 2.4 Условные запросы и кэширование

- Валидаторы, условные заголовки, обновление кэша, защита от потерянного обновления (оптимистическая блокировка) — [MDN: HTTP conditional requests](https://developer.mozilla.org/en-US/docs/Web/HTTP/Guides/Conditional_requests)
- Cache-Control: кто и сколько хранит ответ — [MDN: HTTP caching](https://developer.mozilla.org/en-US/docs/Web/HTTP/Guides/Caching)
- Раздел 12.5: целостность данных — повтор запроса, условные изменения — [Lauret, гл. 12](https://www.manning.com/preview/the-design-of-web-apis-second-edition/chapter-12)

### 2.5 Безопасность

- Разделы 12.3, 12.4, 12.7, 12.8, 12.10: только нужные данные и операции, кто что видит и делает, scope, ошибки без утечек — [Lauret, гл. 12](https://www.manning.com/preview/the-design-of-web-apis-second-edition/chapter-12)
- Доступ к чужому объекту по идентификатору (BOLA) — [OWASP API1:2023](https://api-security.owasp.org/editions/2023/en/0xa1-broken-object-level-authorization/)

### 2.6 Изменения и версии

- Разделы 15.2, 15.4, 15.7: ломающие изменения, версия API, устаревание в OpenAPI — [Lauret, гл. 15](https://www.manning.com/preview/the-design-of-web-apis-second-edition/chapter-15)

## 3. После основного маршрута

### 3.1 Webhooks

- Разделы «What Are Webhooks?», «Trade-Offs», «When to Use Webhooks»: webhook против периодического опроса — [Learning API Styles, гл. 9](https://www.oreilly.com/library/view/learning-api-styles/9781098153984/ch09.html)
