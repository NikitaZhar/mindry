# Учебный план «Java в Azure»: от нуля до профессионального уровня

> Составлен 30.11.2026. Цель плана — профессионально разрабатывать и эксплуатировать Java-приложения в Azure, получить бейджи и сертификаты, накопить практический опыт.
> Опорные версии: **Java 25 LTS** (сентябрь 2025), **Spring Boot 4 / Spring Framework 7** (ноябрь 2025), **Azure Container Apps** как основная платформа для Spring вместо выводимого из эксплуатации Azure Spring Apps.
> Этот план связан с двумя предыдущими: **AZ-104** (инфраструктура Azure) и **REST API** (дизайн API). Ссылки на них даны в нужных местах.

---

## Содержание

- [Часть A. Анализ: сертификации, ресурсы, книги](#часть-a-анализ-сертификации-ресурсы-книги)
  - [A.1 Важные изменения 2025–2026](#a1-важные-изменения-20252026-учтены-в-плане)
  - [A.2 Сертификации и бейджи: что выбрать](#a2-сертификации-и-бейджи-что-выбрать)
  - [A.3 Курсы и учебные пути](#a3-курсы-и-учебные-пути)
  - [A.4 Книги](#a4-книги)
  - [A.5 Матрица покрытия и выводы](#a5-матрица-покрытия-и-выводы)
- [Часть B. Учебный план](#часть-b-учебный-план)
  - [Блок I. Основы Java](#блок-i-основы-java)
  - [Блок II. Spring Boot и экосистема](#блок-ii-spring-boot-и-экосистема)
  - [Блок III. Java в Azure](#блок-iii-java-в-azure)
  - [Блок IV. Production и продвинутые темы](#блок-iv-production-и-продвинутые-темы)
- [Часть C. Расписание, сертификационные вехи, чек-лист](#часть-c-расписание-сертификационные-вехи-чек-лист)
- [Приложение. Сводный список ссылок](#приложение-сводный-список-ссылок)

---

# Часть A. Анализ: сертификации, ресурсы, книги

## A.1 Важные изменения 2025–2026 (учтены в плане)

| Изменение | Что это значит для вас |
|---|---|
| **AZ-204 выведен из обращения 31.07.2026** и заменён на **AI-200: Azure AI Cloud Developer Associate** ([список выводимых экзаменов](https://learn.microsoft.com/en-us/credentials/retired-certification-exams)) | AZ-204 закрыт. Фокус AI-200 — разработка облачных AI-решений |
| **AI-200 ориентирован на Python**: из языков в профиле кандидата назван только Python ([study guide](https://learn.microsoft.com/en-us/credentials/certifications/resources/study-guides/ai-200)) | Сертификата Microsoft «именно для Java» нет. Концепции AI-200 (контейнеры, Cosmos DB, PostgreSQL + pgvector, Redis, Service Bus, Event Grid, Functions, Key Vault, OpenTelemetry, KQL) отлично ложатся на Java-стек, но на экзамене придётся читать Python-код |
| **Azure Spring Apps выводится из эксплуатации 31.03.2028** ([объявление](https://learn.microsoft.com/en-us/azure/spring-apps/basic-standard/retirement-announcement)) | Не учите Azure Spring Apps как целевую платформу. Её место заняли Azure Container Apps с Java-функциями (managed Eureka, Config Server, JVM-метрики) |
| **Java 25 — текущий LTS**; у Oracle появился экзамен **1Z0-831 (Java SE 25 Developer Professional)** рядом с действующим 1Z0-830 (Java SE 21) | Учите Java 25. Перед записью сверьте код экзамена в каталоге Oracle MyLearn |
| **Spring Boot 4.0** (ноябрь 2025): baseline Java 17, полноценная поддержка Java 25, Jackson 3, модульность, API versioning, встроенный `@Retryable` | Большинство книг по Spring ещё на Boot 3. План опирается на официальную документацию и книги 2026 года |

## A.2 Сертификации и бейджи: что выбрать

| Credential | Тип | Цена | Что подтверждает | Рекомендация |
|---|---|---|---|---|
| **Бейджи (trophies) Microsoft Learn** за learning paths «Java on Azure» | Бейдж | Бесплатно | Прохождение учебных путей | ✅ Собрать все по ходу плана (этапы 9–14) |
| **Oracle Certified Professional: Java SE 25 Developer (1Z0-831)** или **SE 21 (1Z0-830)** — [обзор Java-сертификаций](https://dev.java/learn/java-cert-overview/) · [Oracle MyLearn](https://mylearn.oracle.com/) | Сертификат (бессрочный) | ~$245 | Глубокое знание языка и Core API | ✅ **Главная Java-сертификация.** 50 вопросов, 120 мин, проходной балл 68%. Сдавать после этапа 5 |
| **Spring Certified Professional** (Broadcom) — [Spring Academy](https://spring.academy/) · [learning path](https://spring.io/training) | Сертификат | Курсы бесплатно, ваучер платный | Spring Framework + Spring Boot | Опционально после этапа 8. Подготовку можно вести параллельно с Azure-практикой |
| **Microsoft Applied Skills: Deploy cloud-native apps using Azure Container Apps** — [страница](https://learn.microsoft.com/en-us/credentials/applied-skills/deploy-cloud-native-apps-using-azure-container-apps) | Applied Skill (лабораторный ассессмент) | Бесплатно | Практика: Container Apps, CI, масштабирование, ревизии | ✅ После этапа 11 |
| **Microsoft Certified: Azure AI Cloud Developer Associate (AI-200)** — [сертификация](https://learn.microsoft.com/en-us/credentials/certifications/azure-ai-cloud-developer-associate/) · [study guide](https://aka.ms/aI200-StudyGuide) | Сертификат (продление ежегодно) | ~$165 | Разработка облачных решений в Azure | Опционально после AI-блока. Сверьте темы со study guide и добавьте практику программирования на Python |
| **AZ-900 Azure Fundamentals** | Сертификат | ~$99 | Основы Azure | Не нужен, если идёте по плану AZ-104 |
| **AZ-104** (ваш предыдущий план) | Сертификат | — | Администрирование | Сильно помогает в блоке III |
| **GitHub Actions (GH-200)** | Сертификат | ~$99 | CI/CD | Опционально, после этапа 16 |

## A.3 Курсы и учебные пути

**Ресурсы для сквозной практики**

- [Java and AI on Azure Container Apps — Azure Samples](https://azure-samples.github.io/java-on-aca/). Лабы 1–2: архитектура Petclinic, развёртывание в ACA, MySQL, ACR и managed identity. Лаба 3: Azure OpenAI. Лабы 4–5: мониторинг и доступ к БД через managed identity. Используйте лабы 1–2 как образец для этапа 11, а 4–5 — по мере работы над мониторингом и доступом к данным. Для «Библиотеки» используйте PostgreSQL из этапа 12.
- [Java Runtimes and Azure Container Apps Workshop](https://azure.github.io/aca-java-runtimes-workshop/). Контейнеризация и сравнение Spring Boot, Quarkus и Micronaut с PostgreSQL. Выборочно на этапе 17.2 для методики замеров.
- [Well-Architected: рекомендации для Azure Container Apps](https://learn.microsoft.com/en-us/azure/well-architected/service-guides/azure-container-apps). Ревизии, сеть, идентичность, масштабирование, мониторинг и стоимость. Используйте при выполнении этапов 14–17 и проверке итогового проекта.

### Официальные бесплатные (Microsoft)

| Ресурс | Содержание | Оценка |
|---|---|---|
| [Learn path: **Get started with Java on Azure**](https://learn.microsoft.com/en-us/training/paths/get-started-java-azure/) (7 модулей) | Введение · Выбор сервиса · Quarkus → Container Apps · Tomcat → App Service · Event-driven (Functions + Event Hubs + Cosmos DB) · Jakarta EE → JBoss EAP · Контейнеры → AKS | **Ядро блока III**, с бейджем |
| [Learn path: **Expand the capabilities for Java apps on Azure**](https://learn.microsoft.com/en-us/training/paths/expand-capabilities-java-azure/) | Jakarta EE на JBoss EAP · Вход через Entra ID в Java web apps | С бейджем; в некоторых локалях путь шире (Service Bus, Redis, Blob) |
| [Learn path: **Best practices for Java apps on Azure**](https://learn.microsoft.com/en-us/training/paths/best-practices-java-azure/) (4 модуля) | Секреты (Zero Trust) · Мониторинг · Автомасштабирование · CI/CD (GitHub Actions / Azure Pipelines + Terraform) | **Ядро блока IV**, с бейджем |
| [Learn path: **Build great solutions with the Microsoft Azure Well-Architected Framework**](https://learn.microsoft.com/en-us/training/paths/azure-well-architected-framework/) (6 модулей, Beginner) | Введение · Reliability · Security · Cost Optimization · Operational Excellence · Performance Efficiency | **Архитектурная рамка для блока IV** и итогового проекта, с бейджем |
| [Learn module: **Deploy a Spring Boot app to Azure Container Apps**](https://learn.microsoft.com/en-us/training/modules/java-spring-on-azure-container-apps/) | Spring Boot + PostgreSQL в ACA, встроенный Java-стек | Обязательно |
| [**Azure for Java developers**: документация](https://learn.microsoft.com/en-us/azure/developer/java/) | Quickstarts, SDK, Spring Cloud Azure, контейнеры, миграция, AI | Главный справочник |
| [**Java and AI for Beginners**](https://aka.ms/java-ai-beginners) (видео-серия, 2025) | OpenAI Java SDK, Spring AI, LangChain4j, Azure OpenAI | Для этапа 18 |
| [YouTube: **Java at Microsoft**](https://www.youtube.com/@JavaAtMicrosoft) | Доклады JDConf, туториалы | Фоном |

### Java и Spring

| Ресурс | Формат | Цена | Оценка |
|---|---|---|---|
| [**dev.java/learn**](https://dev.java/learn/) (Oracle) | Официальные туториалы: First Steps · Language · API · Organizing · JVM · Security | Бесплатно | **Основной источник по языку** |
| [**MOOC.fi Java Programming**](https://java-programming.mooc.fi/) (Хельсинкский университет) | Курс с сотнями автоматически проверяемых задач | Бесплатно | Лучшая практика для новичка |
| [**Spring Academy**](https://spring.academy/) | Курсы + лабы: Spring Framework Essentials, Spring Boot, REST API with Spring Boot, Spring Security и др. | Бесплатно | **Официальная подготовка к Spring Certified Professional** |
| [**Spring Guides**](https://spring.io/guides) | Короткие пошаговые гайды | Бесплатно | Для практики |
| Pearson / Simon Roberts: *Java SE 21 Developer (1Z0-830)* — [O'Reilly](https://www.oreilly.com/library/view/java-se-21/9780135461846/) | Видео, 22 ч | Подписка | Подготовка к OCP |
| [**Enthuware**](https://enthuware.com/) / MyExamCloud | Тесты OCP | ~$10–30 | Лучшие тренажёры к OCP |

## A.4 Книги

| Книга | Год / версия | Роль в плане |
|---|---|---|
| **Cay Horstmann. *Core Java, Vol. I — Fundamentals*, 14th ed.** | Java 25 | **Основной учебник языка** (этапы 1–3) |
| **Cay Horstmann. *Core Java, Vol. II — Advanced Features*, 14th ed.** | Java 25, окт. 2025 | Продвинутые API: потоки, I/O, БД, модули (этапы 3–4) |
| **Joshua Bloch. *Effective Java*, 3rd ed.** | 2017, до Java 9 | Обязательно: идиомы и качество кода (этап 3). Язык новее, но принципы вечны |
| **Scott Selikoff, Jeanne Boyarsky. *OCP Java SE 21 Developer Study Guide (Exam 1Z0-830)*** (Sybex) | 2025 | **Подготовка к OCP** (этап 5) |
| **Khalid Mughal, Vasily Strelnikov. *OCP Java SE 21 / SE 17 Programmer's Guide*** (Oracle Press) | 2025, ~2000 стр. | Альтернативный справочник к OCP |
| **Benjamin Evans et al. *The Well-Grounded Java Developer*, 2nd ed.** | 2022, Java 17 | JVM, байткод, конкурентность, тестирование (этап 4) |
| **Brian Goetz. *Java Concurrency in Practice*** | 2006 | Классика по многопоточности (этап 4) |
| **Laurentiu Spilca. *Spring Start Here*** (Manning) | 2021 | Мягкий вход в Spring (этап 6) |
| ***Learning Spring Boot 4*, 4th ed.** (Packt) | 2026, Boot 4 | **Основная книга по Spring Boot** (этапы 6–8): конфигурация, native, virtual threads, messaging, observability, Spring AI |
| **Laurentiu Spilca. *Spring Security in Action*, 2nd ed.** | 2024, Security 6 | Этап 7 |
| **Thomas Vitale. *Cloud Native Spring in Action*** (Manning) | 2022, Boot 2.x / K8s | Выборочно: гл. 2 и 6 — cloud-native и контейнеры, гл. 13 — наблюдаемость, гл. 15 — этапы доставки. Практика с Kubernetes и Argo CD — для ветки AKS |
| **Ben Evans, James Gough. *Optimizing Cloud Native Java*, 2nd ed.** | 2024 | Методология измерений, профилирование и производительность JVM в облаке (этап 17.2) |
| **Michael Nygard. [*Release It!*, 2nd ed.](https://www.fora.pragprog.com/titles/mnee2/)** | 2018 | Опционально на этапе 17.3: каскадные отказы, таймауты, circuit breaker, bulkheads и перегрузка |
| **Mark Heckler. *Spring Boot: Up and Running*** | 2021 | Альтернатива для практиков |

## A.5 Матрица покрытия и выводы

● — глубоко, ◐ — частично, пусто — нет

| Тема | dev.java / Core Java | OCP Guides | Spring Academy / Boot 4 book | MS Learn Java paths | Azure Java docs | Cloud Native Spring |
|---|---|---|---|---|---|---|
| Язык Java 25 | ● | ● | | | | |
| JVM, конкурентность | ● | ◐ | ◐ | | ◐ | |
| Spring Boot, REST, Data, Security | | | ● | ◐ | ◐ | ● |
| Контейнеры Java | | | ◐ | ● | ● | ● |
| App Service / ACA / AKS / Functions | | | | ● | ● | |
| Azure SDK, Spring Cloud Azure | | | | ◐ | ● | |
| Passwordless, Managed Identity, Key Vault | | | | ● | ● | |
| Мониторинг (App Insights, OTel) | | | ◐ | ● | ● | ◐ |
| CI/CD, IaC | | | | ● | ◐ | ● |
| AI (Spring AI, LangChain4j) | | | ◐ | | ● | |
| Миграция и модернизация | | | | ◐ | ● | |

**Выводы**
1. Ни один ресурс не покрывает всё. Связка такая: **язык** — dev.java + Core Java; **Spring** — Spring Academy + Learning Spring Boot 4; **Azure** — три learning path Microsoft Learn + документация Azure for Java developers.
2. Модули Microsoft Learn местами устарели: часть упражнений ещё использует Azure Spring Apps. Проходите их, но новые деплои делайте в **Container Apps**.
3. Сертификационные вехи привязаны к темам: OCP после Java, Spring Professional после Spring, Applied Skills после лабораторных ACA, AI-200 по желанию после AI-блока. Подготовку к экзаменам можно вести параллельно с Azure-практикой.

---

# Часть B. Учебный план

**Обозначения:** 📘 курс / Learn · 📄 документация · 📗 книга · 🛠 инструмент · 🧪 практика · 🏅 бейдж или сертификат · ✅ проверь себя

---

**Основной маршрут для Spring Boot на Azure:** после этапов 6–7 переходите к развёртыванию «Библиотеки». Подготовку к Oracle OCP и Spring Certified Professional можно вести параллельно с этапами 9–11. AI-200 — отдельная опция после AI-блока для тех, кому нужен экзамен по облачным AI-решениям. Для него предусмотрите отдельную практику на Python.

## Блок I. Основы Java

### Этап 0. Пререквизиты (1–2 недели)

#### 0.1 Инструменты разработчика
- Git: 📗 [Pro Git (рус.)](https://git-scm.com/book/ru/v2), гл. 1–3 · GitHub: 📘 [GitHub Skills](https://skills.github.com/)
- Терминал: bash (Linux/WSL) или PowerShell
- IDE: [IntelliJ IDEA Community](https://www.jetbrains.com/idea/download/) или [VS Code + Extension Pack for Java](https://code.visualstudio.com/docs/java/java-tutorial)

#### 0.2 Сети, HTTP, REST
- Ваш план **REST API**, этапы 0–3 (HTTP, curl, Postman)

#### 0.3 SQL
- 📘 [SQLBolt](https://sqlbolt.com/) (интерактивно) · [PostgreSQL Tutorial](https://www.postgresql.org/docs/current/tutorial.html)

#### 0.4 Основы Azure
- Ваш план **AZ-104**, этапы 0–3 (подписки, RG, RBAC, CLI). Либо минимум: 📘 [AZ-900 learning paths](https://learn.microsoft.com/en-us/training/paths/microsoft-azure-fundamentals-describe-cloud-concepts/)

---

### Этап 1. Язык Java: первые шаги (2–3 недели)

#### 1.1 JDK, первая программа, jshell
- 📄 [dev.java: Your First Steps in Java](https://dev.java/learn/first-steps/)
- 🛠 JDK 25: [Microsoft Build of OpenJDK](https://learn.microsoft.com/en-us/java/openjdk/download) (используется в Azure) или [Eclipse Temurin](https://adoptium.net/)
- 🛠 [SDKMAN!](https://sdkman.io/) для переключения версий JDK

#### 1.2 Синтаксис и типы
- 📄 [dev.java: Getting to Know the Language](https://dev.java/learn/language/): переменные, примитивы, операторы, управляющие конструкции, массивы, String, text blocks
- 📗 Core Java I, гл. 1–3
- 📘 [MOOC.fi Java Programming I](https://java-programming.mooc.fi/), части 1–7

#### 1.3 ООП
- 📄 dev.java: классы и объекты, наследование, интерфейсы, enum
- **Records**, **sealed classes**, **pattern matching** (`instanceof`, `switch`), record patterns
- Java 25: compact source files, instance `main` methods, flexible constructor bodies
- 📗 Core Java I, гл. 4–6

#### 1.4 Исключения
- 📄 [dev.java: Exceptions](https://dev.java/learn/exceptions/) · 📗 Core Java I, гл. 7

✅ Решите 50+ задач из MOOC.fi части I. Объясните разницу между record и обычным классом; когда стоит выбирать sealed interface.

---

### Этап 2. Core API и инструменты сборки (2–3 недели)

#### 2.1 Generics и коллекции
- 📄 [dev.java: Generics](https://dev.java/learn/generics/) · [Collections Framework](https://dev.java/learn/api/collections-framework/)
- Sequenced Collections (Java 21+) · 📗 Core Java I, гл. 8–9

#### 2.2 Лямбды и Stream API
- 📄 [dev.java: Lambdas](https://dev.java/learn/lambdas/) · [Streams](https://dev.java/learn/api/streams/)
- `Optional`, collectors, stream gatherers (Java 24+)

#### 2.3 Date-Time, строки, I/O
- 📄 [dev.java: Date Time API](https://dev.java/learn/date-time/) · [Java I/O (NIO.2)](https://dev.java/learn/java-io/)

#### 2.4 Maven и Gradle
- 📄 [Maven in 5 Minutes](https://maven.apache.org/guides/getting-started/maven-in-five-minutes.html) · [Gradle: Building Java Applications](https://docs.gradle.org/current/samples/sample_building_java_applications.html)
- Зависимости, BOM, плагины, multi-module

#### 2.5 Тестирование
- 📄 [JUnit User Guide](https://docs.junit.org/current/user-guide/) · [AssertJ](https://assertj.github.io/doc/) · [Mockito](https://site.mockito.org/)
- TDD-цикл на маленьких задачах

🧪 Консольное приложение «Учёт книг» (связь с REST-планом): Maven, records, коллекции, streams, JSON (Jackson), JUnit-тесты с покрытием ≥ 80%.

---

### Этап 3. Качество кода и идиомы (1–2 недели)
- 📗 **Effective Java** — минимум: создание объектов (items 1–9), equals/hashCode (10–14), классы и интерфейсы (15–25), generics (26–33), лямбды и streams (42–48), исключения (69–77)
- 📄 [dev.java: Organizing your Application](https://dev.java/learn/organizing/): пакеты, модули JPMS, jar
- 🛠 Статический анализ: [SpotBugs](https://spotbugs.github.io/), [Checkstyle](https://checkstyle.org/), SonarLint в IDE
- ✅ Отрефакторите проект этапа 2 по советам Effective Java и добейтесь нуля предупреждений от SonarLint.

---

### Этап 4. JVM, конкурентность, данные (2–3 недели)

#### 4.1 JVM
- 📄 [dev.java: Getting to know the JVM](https://dev.java/learn/jvm/): class loading, JIT, GC (G1, ZGC), heap и stack
- 🛠 `jcmd`, JDK Flight Recorder + [JDK Mission Control](https://www.oracle.com/java/technologies/jdk-mission-control.html), VisualVM
- 📗 The Well-Grounded Java Developer, части 1–2

#### 4.2 Многопоточность и virtual threads
- 📄 [dev.java: Concurrency](https://dev.java/learn/concurrency/) · [Virtual Threads](https://docs.oracle.com/en/java/javase/25/core/virtual-threads.html)
- ExecutorService, CompletableFuture, locks, atomics; structured concurrency и scoped values (Java 25)
- 📗 Java Concurrency in Practice, гл. 1–8 · Core Java II, гл. 10

#### 4.3 JDBC
- 📄 [JDBC Tutorial](https://docs.oracle.com/javase/tutorial/jdbc/basics/index.html) · пул соединений [HikariCP](https://github.com/brettwooldridge/HikariCP)
- 🧪 Подключение к локальному PostgreSQL в Docker

#### 4.4 Безопасность JDK
- 📄 [dev.java: Fundamentals of Security](https://dev.java/learn/security/): TLS, keystore, криптография

✅ Сравните throughput HTTP-клиента на platform и virtual threads (1000 параллельных запросов). Снимите JFR-запись и найдите в ней «горячий» метод.

---

### Этап 5. 🏅 Сертификация Oracle OCP (3–6 недель подготовки)
- 📄 Выберите экзамен: **1Z0-831 (Java SE 25)** — новейший, или **1Z0-830 (Java SE 21)** — с более зрелыми материалами. Темы экзаменов почти одинаковы. [Обзор](https://dev.java/learn/java-cert-overview/) · [1Z0-830 на MyLearn](https://mylearn.oracle.com/ou/exam/java-se-21-developer-professional-1z0-830/105037/139080/220555)
- 📗 Sybex *OCP Java SE 21 Study Guide* (Selikoff, Boyarsky), прочитать полностью вместе с review questions
- 📗 Для 1Z0-831 дополнительно: изменения Java 22–25 (flexible constructor bodies, module import declarations, compact source files, stream gatherers)
- 🛠 Тренажёры: Enthuware (лучший), MyExamCloud. Цель — ≥ 80% стабильно
- 🎬 Опционально: Simon Roberts, *Java SE 21 Developer (1Z0-830)*, O'Reilly
- ✅ Готовность: 3 полных mock-экзамена подряд ≥ 80%, без пропусков по времени

---

## Блок II. Spring Boot и экосистема

### Этап 6. Spring Core и Spring Boot (2–3 недели)

#### 6.1 IoC/DI, бины, конфигурация
- 📘 [Spring Academy: Spring Framework Essentials](https://spring.academy/courses)
- 📗 Spring Start Here, гл. 1–6
- 📄 [Spring Framework Reference: Core](https://docs.spring.io/spring-framework/reference/core.html)

#### 6.2 Spring Boot 4
- 📘 Spring Academy: Spring Boot
- 📄 [Spring Boot Reference](https://docs.spring.io/spring-boot/) · [Spring Boot 4.0 Release Notes](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Release-Notes) · [Migration Guide 3.5 → 4.0](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide)
- 🛠 [start.spring.io](https://start.spring.io/)
- Auto-configuration, starters, профили, `@ConfigurationProperties`, externalized config, Actuator
- 📗 Learning Spring Boot 4, части 1–2

#### 6.3 REST API на Spring
- 📘 [Spring Academy: Building a REST API with Spring Boot](https://spring.academy/courses/building-a-rest-api-with-spring-boot)
- 📄 [Spring Web MVC](https://docs.spring.io/spring-framework/reference/web/webmvc.html) · `ProblemDetail` (RFC 9457) · API versioning (новое в Spring 7) · [springdoc-openapi](https://springdoc.org/)
- Связь с REST-планом: реализуйте «Библиотеку» на Spring Boot 4

---

### Этап 7. Данные, безопасность, тестирование (2–3 недели)

#### 7.1 Spring Data JPA
- 📄 [Spring Data JPA Reference](https://docs.spring.io/spring-data/jpa/reference/) · [Hibernate ORM](https://hibernate.org/orm/documentation/)
- Entity, relations, транзакции, N+1, проекции; миграции через [Flyway](https://documentation.red-gate.com/fd) или Liquibase

#### 7.2 Spring Security
- 📄 [Spring Security Reference](https://docs.spring.io/spring-security/reference/) · 📗 Spring Security in Action 2e
- SecurityFilterChain, OAuth2 Resource Server (JWT), method security. Связь с REST-планом, этап 7

#### 7.3 Тестирование Spring
- 📄 [Spring Boot Testing](https://docs.spring.io/spring-boot/reference/testing/index.html): `@SpringBootTest`, slices (`@WebMvcTest`, `@DataJpaTest`), `RestTestClient`
- 🛠 [Testcontainers](https://testcontainers.com/guides/): реальные PostgreSQL и Kafka в тестах

#### 7.4 Наблюдаемость приложения
- 📄 [Spring Boot Actuator](https://docs.spring.io/spring-boot/reference/actuator/index.html) · [Micrometer](https://docs.micrometer.io/micrometer/reference/) (метрики + tracing)

🧪 «Библиотека» v2: PostgreSQL + JPA + Flyway, Spring Security (JWT), Testcontainers, Actuator и Micrometer.

---

### Этап 8. 🏅 Spring Certified Professional + альтернативы Spring (2–4 недели)

#### 8.1 Подготовка к сертификации
- 📘 [Spring Certified Professional learning path](https://spring.io/training) (бесплатно на Spring Academy), ваучер покупается отдельно
- 🛠 Практические тесты на Udemy (например, «Spring Professional Certification Practice Exams»)

#### 8.2 Обзор альтернатив (чтобы понимать рынок и модули Microsoft Learn)
- **Quarkus:** 📄 [Quarkus Guides](https://quarkus.io/guides/) — пригодится в модуле Learn «Quarkus → Container Apps»
- **Jakarta EE 11:** 📄 [Jakarta EE Tutorial](https://jakarta.ee/learn/) — для модуля «Jakarta EE → JBoss EAP»
- Micronaut: обзорно

---

## Блок III. Java в Azure

### Этап 9. Фундамент: Java-разработчик в Azure (1–2 недели)

#### 9.1 Обзор платформы
- 📘 [Introduction to Java on Azure](https://learn.microsoft.com/en-us/training/modules/intro-to-java-azure/)
- 📘 [Choose the right Azure service for deploying your Java application](https://learn.microsoft.com/en-us/training/modules/java-target-destinations/)
- 📄 [Azure for Java developers](https://learn.microsoft.com/en-us/azure/developer/java/)

#### 9.2 Инструменты
- 📄 [Azure CLI](https://learn.microsoft.com/en-us/cli/azure/) · [Azure Developer CLI (azd)](https://learn.microsoft.com/en-us/azure/developer/azure-developer-cli/) · [Java-шаблоны azd](https://azure.github.io/awesome-azd/?tags=java)
- 📄 [Azure Toolkit for IntelliJ](https://learn.microsoft.com/en-us/azure/developer/java/toolkit-for-intellij/) · [Java on Azure в VS Code](https://code.visualstudio.com/docs/java/java-on-azure)
- 📄 [Supported JDKs / Microsoft Build of OpenJDK](https://learn.microsoft.com/en-us/java/openjdk/)

#### 9.3 Azure SDK for Java и аутентификация
- 📄 [Azure SDK for Java](https://learn.microsoft.com/en-us/azure/developer/java/sdk/): Maven BOM, клиенты, async, retry, логирование
- 📄 [Identity and authentication — DefaultAzureCredential](https://learn.microsoft.com/en-us/azure/developer/java/sdk/identity): локально через Azure CLI, в облаке через Managed Identity
- 📄 [Spring Cloud Azure](https://learn.microsoft.com/en-us/azure/developer/java/spring-framework/): starters, auto-configuration, `spring-cloud-azure-dependencies`
- До подключения первого стартера проверьте совместимость выбранных версий JDK, Spring Boot и Spring Cloud Azure BOM. Зафиксируйте версии в сборке и README. [Spring Cloud Azure Developer Guide](https://learn.microsoft.com/en-us/azure/developer/java/spring-framework/developer-guide-overview)

✅ Из локального Java-приложения запишите файл в Blob Storage через `DefaultAzureCredential` без ключей, только с ролью RBAC (связь с AZ-104: этапы 3–4).

---

### Этап 10. Контейнеризация Java (1 неделя)
- 📄 [Containerize Java apps — overview](https://learn.microsoft.com/en-us/azure/developer/java/containers/overview): JVM в контейнере, память, CPU, `-XX:MaxRAMPercentage`
- 🛠 Сборка образов: Dockerfile (multi-stage) · [Jib](https://github.com/GoogleContainerTools/jib) · [Spring Boot Buildpacks](https://docs.spring.io/spring-boot/reference/packaging/container-images/cloud-native-buildpacks.html)
- 🛠 [Azure Container Registry](https://learn.microsoft.com/en-us/azure/container-registry/) и ACR Tasks (входят в AI-200)
- 📗 Cloud Native Spring in Action, гл. 2 и 6 (принципы cloud-native и контейнеризация Spring Boot)
- 🧪 Образ «Библиотеки» ≤ 250 МБ, запуск без root, health-probes через Actuator

---

### Этап 11. Хостинг Java в Azure (3–4 недели)

#### 11.1 Azure App Service (Java SE, Tomcat, JBoss EAP)
- 📘 [Deploy a Java web app to a Tomcat server on Azure App Service](https://learn.microsoft.com/en-us/training/modules/create-java-webapp-to-app-service-linux/)
- 📘 [Deploy a Jakarta EE application to Azure (JBoss EAP)](https://learn.microsoft.com/en-us/training/modules/deploy-java-ee-app-to-jboss-app-service/)
- 📄 [Quickstart: Java на App Service](https://learn.microsoft.com/en-us/azure/app-service/quickstart-java) · [Configure Java apps](https://learn.microsoft.com/en-us/azure/app-service/configure-language-java-deploy-run)
- Maven Plugin for Azure Web Apps, deployment slots, app settings → env vars

#### 11.2 Azure Container Apps: основная платформа для Spring
- 📘 [Deploy a Spring Boot app to Azure Container Apps](https://learn.microsoft.com/en-us/training/modules/java-spring-on-azure-container-apps/)
- 📘 [Deploy a Quarkus application to Azure Container Apps](https://learn.microsoft.com/en-us/training/modules/deploy-java-quarkus-azure-container-app-postgres/)
- 📄 [Java on Azure Container Apps — overview](https://learn.microsoft.com/en-us/azure/container-apps/java-overview): JVM-метрики, автоматическая подгонка памяти, managed Java components (Eureka, Config Server, Spring Boot Admin)
- 📄 Revisions, ingress, KEDA-scaling, secrets, Dapr (обзорно)
- 📄 Если встретите Azure Spring Apps: [миграция в Container Apps](https://learn.microsoft.com/en-us/azure/spring-apps/migration/migrate-to-azure-container-apps-overview)
- 🏅 После этапа: **Applied Skills — Deploy cloud-native apps using Azure Container Apps**

🧪 **Первый деплой «Библиотеки».** Возьмите API из этапа 7 или готовый проект из плана по REST API. Опубликуйте собранный на этапе 10 образ в ACR, разверните его в ACA и проверьте health endpoint и один REST-запрос. Зафиксируйте параметры окружения и шаги повторного деплоя в README. Подключение к Azure PostgreSQL завершите на этапе 12.

#### 11.3 Azure Kubernetes Service
- 📘 [Containerize and deploy a Java app to Azure (AKS)](https://learn.microsoft.com/en-us/training/modules/containerize-deploy-java-app-aks/)
- 📄 [AKS documentation](https://learn.microsoft.com/en-us/azure/aks/): манифесты, probes, HPA, workload identity

#### 11.4 Azure Functions на Java
- 📄 [Azure Functions Java developer guide](https://learn.microsoft.com/en-us/azure/azure-functions/functions-reference-java) · [Quickstart (Maven)](https://learn.microsoft.com/en-us/azure/azure-functions/create-first-function-cli-java)
- Triggers и bindings (HTTP, Timer, Queue, Service Bus, Cosmos DB); Flex Consumption plan; Durable Functions обзорно

#### 11.5 Выбор платформы
- ✅ Таблица выбора для своих сценариев: App Service, Container Apps, AKS или Functions (контроль, стоимость, масштабирование, сложность)

---

### Этап 12. Данные в Azure (2–3 недели)

#### 12.1 Azure Database for PostgreSQL / MySQL (passwordless)
- 📄 [Deploy a Spring app with a passwordless connection to an Azure database](https://learn.microsoft.com/en-us/azure/developer/java/spring-framework/deploy-passwordless-spring-database-app)
- 📄 [Service Connector](https://learn.microsoft.com/en-us/azure/service-connector/overview)
- pgvector обзорно (детально в этапе 18)

🧪 **Подключение «Библиотеки» к PostgreSQL.** Настройте доступ приложения через managed identity и проверьте, что REST API читает и сохраняет запись в Azure PostgreSQL. Дополните README настройками идентичности и подключением к БД. На этапе 14 повторите проверку с приватным доступом.

#### 12.2 Azure Cosmos DB for NoSQL
- 📄 [Quickstart: Java SDK](https://learn.microsoft.com/en-us/azure/cosmos-db/nosql/quickstart-java) · [Spring Data Azure Cosmos DB](https://learn.microsoft.com/en-us/azure/cosmos-db/nosql/how-to-java-spring-data)
- Partition key, RU, consistency levels, indexing policy, change feed processor (всё есть в AI-200)
- 📘 [Build a real-time event-driven Java solution in Azure](https://learn.microsoft.com/en-us/training/modules/deploy-real-time-event-driven-app/)

#### 12.3 Кэш: Azure Managed Redis
- 📄 [Azure Managed Redis](https://learn.microsoft.com/en-us/azure/redis/overview) + Spring Data Redis / Spring Cache; кэш HTTP-сессий

#### 12.4 Blob Storage
- 📄 [Blob Storage Java SDK quickstart](https://learn.microsoft.com/en-us/azure/storage/blobs/storage-quickstart-blobs-java) · Spring Cloud Azure Storage

---

### Этап 13. Интеграция и сообщения (1–2 недели)
- **Service Bus:** 📄 [Use Service Bus in Spring applications](https://learn.microsoft.com/en-us/azure/developer/java/spring-framework/using-service-bus-in-spring-applications): JMS, Spring Cloud Stream binder, dead-letter, topics и subscriptions
- **Event Hubs** (через Kafka API): 📄 [Event Hubs for Apache Kafka](https://learn.microsoft.com/en-us/azure/event-hubs/azure-event-hubs-kafka-overview) + Spring Kafka
- **Event Grid:** 📄 [Event Grid overview](https://learn.microsoft.com/en-us/azure/event-grid/overview): фильтры, custom events, retry
- 📗 Learning Spring Boot 4, гл. 12 (messaging)
- 🧪 «Библиотека»: событие «книга выдана» → Service Bus topic → Java-функция → письмо или лог; сценарий с dead-letter

✅ **Проверьте повторную доставку.** Обработайте один и тот же идентификатор события дважды и убедитесь, что уведомление создаётся один раз. В учебной среде отправьте тестовое сообщение в DLQ и опишите, как выяснить причину и повторить обработку после исправления. Глава 12 *Learning Spring Boot 4* даёт общие паттерны на примерах Kafka. Для Service Bus используйте его документацию. Transactional outbox — опциональное усложнение, если нужно обеспечить публикацию события после фиксации выдачи в PostgreSQL. [Обнаружение дубликатов в Service Bus](https://learn.microsoft.com/en-us/azure/service-bus-messaging/duplicate-detection)

---

### Этап 14. Безопасность в Azure (1–2 недели)
- 📘 [Manage secrets in Java applications — Zero Trust and Zero Secrets](https://learn.microsoft.com/en-us/training/modules/manage-secrets-java-applications-zero-trust/)
- 📘 [Understand sign-in with Microsoft Entra ID in Java web apps](https://learn.microsoft.com/en-us/training/modules/azure-java-app-enable-authentication-authorization/)
- 📄 [Spring Boot + Microsoft Entra ID](https://learn.microsoft.com/en-us/azure/developer/java/spring-framework/configure-spring-boot-starter-java-app-with-azure-active-directory) · [MSAL4J](https://learn.microsoft.com/en-us/entra/msal/java/)
- 📄 [Key Vault в Spring Boot](https://learn.microsoft.com/en-us/azure/developer/java/spring-framework/configure-spring-boot-starter-java-app-with-azure-key-vault) · [Azure App Configuration + Spring](https://learn.microsoft.com/en-us/azure/azure-app-configuration/quickstart-java-spring-app) (feature flags)
- Managed Identity везде, ни одного секрета в коде и переменных окружения
- 🧪 Подключите «Библиотеку» из ACA к Azure PostgreSQL по приватной сети. Проверьте разрешение имени из среды приложения, соединение с БД, получение токена и права пользователя в PostgreSQL. Запишите, по каким признакам различаются ошибки DNS, сетевого доступа и аутентификации или прав. [Рекомендации Microsoft по сети и идентичности в ACA](https://learn.microsoft.com/en-us/azure/well-architected/service-guides/azure-container-apps)
- 🏅 Бейдж пути «Expand the capabilities»

---

## Блок IV. Production и продвинутые темы

> **Сквозная рамка блока IV — Azure Well-Architected Framework (WAF).** Пройдите [введение](https://learn.microsoft.com/en-us/training/modules/azure-well-architected-introduction/) в начале блока. Модули по отдельным принципам изучайте вместе с соответствующими этапами (см. таблицу ниже), а весь путь завершите перед итоговым проектом. 🏅 Бейдж пути «Build great solutions with the Microsoft Azure Well-Architected Framework».
>
> | Модуль WAF | Где применяется в плане |
> |---|---|
> | [Introduction](https://learn.microsoft.com/en-us/training/modules/azure-well-architected-introduction/) | Начало блока IV |
> | [Reliability](https://learn.microsoft.com/en-us/training/modules/azure-well-architected-reliability/) | Этап 17.3 (устойчивость, retry, circuit breaker) |
> | [Security](https://learn.microsoft.com/en-us/training/modules/azure-well-architected-security/) | Повторение этапа 14 (Zero Trust, Managed Identity, Key Vault) |
> | [Cost Optimization](https://learn.microsoft.com/en-us/training/modules/azure-well-architected-cost-optimization/) | Этап 17.1 (scale-to-zero, выбор тарифа) и итоговый проект (расчёт стоимости) |
> | [Operational Excellence](https://learn.microsoft.com/en-us/training/modules/azure-well-architected-operational-excellence/) | Этапы 15–16 (наблюдаемость, CI/CD, IaC) |
> | [Performance Efficiency](https://learn.microsoft.com/en-us/training/modules/azure-well-architected-performance-efficiency/) | Этап 17.2 (тюнинг JVM, native image, кэширование) |
>
> Дополнительно: 📄 [документация Well-Architected Framework](https://learn.microsoft.com/en-us/azure/well-architected/) и 🛠 [Azure Well-Architected Review](https://learn.microsoft.com/en-us/assessments/azure-architecture-review/) (бесплатный опросник-ассессмент).

### Этап 15. Мониторинг и наблюдаемость (1–2 недели)
- 📘 [Monitoring Java applications on Azure](https://learn.microsoft.com/en-us/training/modules/monitor-java-azure/)
- 📄 [Application Insights для Java (OpenTelemetry-агент)](https://learn.microsoft.com/en-us/azure/azure-monitor/app/opentelemetry-enable?tabs=java) · [Java agent configuration](https://learn.microsoft.com/en-us/azure/azure-monitor/app/java-standalone-config)
- Distributed tracing, custom metrics через Micrometer, логи, KQL-запросы (связь с AZ-104, этап 9)
- JVM-диагностика в ACA и App Service: heap dump, thread dump, JFR в облаке
- ✅ Найдите медленный SQL-запрос по trace в Application Insights; настройте alert на p95 > 500 мс

- 📗 *Learning Spring Boot 4*, гл. 13, и *Cloud Native Spring in Action*, гл. 13. Сопоставьте логи, метрики и трассы из примеров со своим наблюдаемым запросом в Application Insights.

### Этап 16. CI/CD и Infrastructure as Code (1–2 недели)
- 📘 [Rapidly develop and deploy Java apps using GitHub Actions or Azure Pipelines](https://learn.microsoft.com/en-us/training/modules/deploy-java-azure-pipeline-terraform/)
- 📄 [GitHub Actions: Deploy to Azure](https://learn.microsoft.com/en-us/azure/developer/github/github-actions) · OIDC (federated credentials) вместо секретов
- IaC: Bicep (связь с AZ-104, этап 7) или [Terraform на Azure](https://learn.microsoft.com/en-us/azure/developer/terraform/); `azd` как связка «код + инфраструктура»
- Пайплайн: build → test (Testcontainers) → scan (Dependabot, CodeQL) → образ в ACR → deploy в ACA (blue/green через revisions)
- 🏅 Бейдж «Best practices for Java apps on Azure» (после этапов 14–17)

🧪 **Обновление и откат в учебном окружении.** Разверните новую ревизию с намеренно некорректной readiness-пробой. Определите причину по логам и убедитесь, что стабильная ревизия продолжает обслуживать запросы. Затем выпустите исправленную ревизию, переключите на неё часть трафика и отработайте возврат трафика на предыдущую. Зафиксируйте команды и результаты smoke-тестов. Если релиз меняет схему БД, проверьте, что предыдущая ревизия совместима с изменённой схемой. [Архитектурные рекомендации для ACA](https://learn.microsoft.com/en-us/azure/well-architected/service-guides/azure-container-apps)

📗 *Cloud Native Spring in Action*, выборочно гл. 15 о проверках и продвижении выпуска между средами.

### Этап 17. Производительность, масштабирование, cloud-native-паттерны (2 недели)

#### 17.1 Автомасштабирование
- 📘 [Drive higher utilization of your Java apps — autoscaling](https://learn.microsoft.com/en-us/training/modules/autoscale-java-azure/)
- KEDA в Container Apps (HTTP, Service Bus scaler); правила autoscale в App Service

#### 17.2 Тюнинг JVM в облаке
- 📗 *Optimizing Cloud Native Java*, 2-е изд.: начните с методологии измерений и профилирования. Возьмите одинаковый сценарий нагрузки и зафиксируйте базовые значения времени запуска, задержек и памяти. Затем меняйте один параметр за раз.
- 📄 [Java memory management in containers](https://learn.microsoft.com/en-us/azure/developer/java/containers/overview)
- Холодный старт: [GraalVM Native Image](https://www.graalvm.org/latest/reference-manual/native-image/) + [Spring Boot native](https://docs.spring.io/spring-boot/reference/packaging/native-image/index.html), AOT cache (Java 24/25), CDS

#### 17.3 Микросервисы и устойчивость
- 📄 [Spring Cloud](https://spring.io/projects/spring-cloud): Config, Gateway, Discovery (managed-компоненты в ACA)
- Resilience: `@Retryable` и concurrency throttling (Spring 7), [Resilience4j](https://resilience4j.readme.io/) (circuit breaker, bulkhead)
- 📄 [Azure Architecture Center: Cloud design patterns](https://learn.microsoft.com/en-us/azure/architecture/patterns/)
- 📗 Опционально: *Release It!*, 2-е изд., разделы про каскадные сбои, таймауты и изоляцию отказов. В учебной среде сделайте одну зависимость медленной и проверьте, что таймаут ограничивает задержку, а остальные запросы продолжают обслуживаться.

### Этап 18. AI-приложения на Java в Azure (2 недели)
- 📘 [Java and AI for Beginners](https://aka.ms/java-ai-beginners)
- 📄 [Develop AI apps with Java на Azure](https://learn.microsoft.com/en-us/azure/developer/java/ai/azure-ai-for-java-developers)
- Фреймворки: [Spring AI](https://docs.spring.io/spring-ai/reference/) · [LangChain4j](https://docs.langchain4j.dev/) · [OpenAI Java SDK](https://github.com/openai/openai-java)
- Azure OpenAI / Microsoft Foundry с Managed Identity; RAG на PostgreSQL + pgvector или Cosmos DB vector search; Redis как семантический кэш
- 🧪 Шаблоны azd: [Java AI templates](https://azure.github.io/awesome-azd/?tags=java&tags=ai)
- 🧪 «Библиотека AI»: семантический поиск книг (embeddings в pgvector) и чат-ассистент на Spring AI

### Этап 19. Миграция и модернизация (1 неделя)
- 📄 [Migrate Java applications to Azure](https://learn.microsoft.com/en-us/azure/developer/java/migration/): Tomcat, JBoss, WebLogic, WebSphere → App Service, ACA, AKS
- 🛠 [Azure Migrate](https://learn.microsoft.com/en-us/azure/migrate/) (discovery Java-приложений) · [OpenRewrite](https://docs.openrewrite.org/) (автоматический апгрейд Java 8/11 → 25, Boot 3 → 4)
- GitHub Copilot app modernization for Java: обзорно, через ту же страницу миграции
- 🏅 Опционально: **AI-200**. По study guide закройте пробелы и выполните отдельные практические задания на Python

### Этап 20. Capstone-проект (2–3 недели)
**«Библиотека» — портфолио-проект на GitHub.** Развивайте приложение, которое уже развернули на этапе 11.

**Базовая версия**

1. Один REST API на Spring Boot и Java 25 в Azure Container Apps, образ в ACR, Azure PostgreSQL с доступом через managed identity. Для клиентских запросов настройте OAuth 2.0 через Entra ID.
2. Воспроизводимая инфраструктура на Bicep или Terraform, документированный запуск и CI/CD через GitHub Actions с OIDC. Из чистого окружения можно поднять приложение и выполнить smoke-тесты по README.
3. Трассировка, логи и алерт в Application Insights. Покажите, как по телеметрии определить причину сбоя. Выполните выпуск новой ревизии и проверенный возврат трафика. Если менялась схема БД, подтвердите совместимость со старой ревизией.
4. README с архитектурной диаграммой, ключевыми ADR, оценкой стоимости, порядком удаления учебных ресурсов и результатом [Well-Architected Review](https://learn.microsoft.com/en-us/assessments/azure-architecture-review/).

**Следующее расширение — один событийный сценарий.** «Книга выдана» → Service Bus → обработчик уведомлений. Покажите идемпотентность обработки и разбор сообщения из DLQ. При необходимости используйте Azure Function.

**Дальнейшие расширения по задаче проекта.** Разделение на сервисы, Cosmos DB и change feed, Managed Redis, Event Grid, управляемые Eureka и Config Server, KEDA, Key Vault и App Configuration, семантический поиск или ассистент. Для каждого выбранного компонента зафиксируйте, какую задачу он решает.

---

# Часть C. Расписание, сертификационные вехи, чек-лист

Ориентир: **~9–10 месяцев по 8–10 часов в неделю** при старте с нуля. Если Java уже знакома, блок I сокращается до 3–4 недель.

| Месяц | Этапы | Веха |
|---|---|---|
| 1 | 0–2 | Базовый Java-проект с тестами |
| 2 | 3–4 | JVM и concurrency |
| 3 | 5 | 🏅 Опционально: подготовка к Oracle OCP, возможна параллельно |
| 4 | 6–7 | REST API на Spring Boot 4 с JPA и Security |
| 5 | 8 | Обзор альтернатив Spring. 🏅 Подготовка к Spring Certified Professional по желанию |
| 6 | 9–11 | 🏅 Бейдж «Get started with Java on Azure» + 🏅 **Applied Skills: Container Apps** |
| 7 | 12–14 | 🏅 Бейдж «Expand the capabilities» |
| 8 | 15–17 | 🏅 Бейдж «Best practices» + 🏅 бейдж «Well-Architected Framework» |
| 9 | 18–19 | 🏅 (опционально) **AI-200** |
| 10 | 20 | «Библиотека» в портфолио: воспроизводимый деплой, диагностика и проверенный откат |

### Чек-лист компетенций
- [ ] Свободно пишу на Java 25: records, sealed, pattern matching, streams, virtual threads
- [ ] Собираю проекты Maven/Gradle, пишу тесты (JUnit, Mockito, Testcontainers)
- [ ] Понимаю JVM: GC, память в контейнере, JFR-диагностика
- [ ] Строю REST API на Spring Boot 4: Data JPA, Security (JWT/OAuth2), Actuator, ProblemDetail
- [ ] Упаковываю приложение в оптимальный образ и публикую в ACR
- [ ] Деплою в App Service, Container Apps, AKS и Functions и знаю, когда что выбирать
- [ ] Подключаюсь к PostgreSQL, Cosmos DB, Redis, Blob, Service Bus и Event Hubs без паролей (Managed Identity)
- [ ] Интегрирую Entra ID, Key Vault, App Configuration
- [ ] Настраиваю Application Insights, пишу KQL, нахожу узкие места по trace
- [ ] Автоматизирую CI/CD (GitHub Actions + OIDC) и IaC (Bicep/Terraform, azd)
- [ ] Различаю сбои DNS, сетевой доступности и прав при подключении к PostgreSQL
- [ ] Выпускаю ревизию ACA, нахожу причину сбоя и возвращаю трафик на стабильную версию
- [ ] Проверяю повторную доставку события и умею обработать сообщение из DLQ
- [ ] Масштабирую через KEDA и autoscale, применяю resilience-паттерны
- [ ] Строю RAG-приложение на Spring AI или LangChain4j с Azure OpenAI
- [ ] Умею мигрировать legacy Java-приложение (Tomcat/JBoss) в Azure
- [ ] Оцениваю архитектуру по пяти принципам Well-Architected Framework и обосновываю компромиссы

---

# Приложение. Сводный список ссылок

### Сертификации
- Oracle Java certs (обзор): https://dev.java/learn/java-cert-overview/ · Oracle MyLearn: https://mylearn.oracle.com/
- Spring Certified Professional: https://spring.io/training · Spring Academy: https://spring.academy/
- AI-200: https://learn.microsoft.com/en-us/credentials/certifications/azure-ai-cloud-developer-associate/ · study guide: https://learn.microsoft.com/en-us/credentials/certifications/resources/study-guides/ai-200
- Applied Skills (Container Apps): https://learn.microsoft.com/en-us/credentials/applied-skills/deploy-cloud-native-apps-using-azure-container-apps
- Retired exams (AZ-204): https://learn.microsoft.com/en-us/credentials/retired-certification-exams

### Microsoft Learn: Java paths
- Get started with Java on Azure: https://learn.microsoft.com/en-us/training/paths/get-started-java-azure/
- Expand the capabilities for Java apps on Azure: https://learn.microsoft.com/en-us/training/paths/expand-capabilities-java-azure/
- Best practices for Java apps on Azure: https://learn.microsoft.com/en-us/training/paths/best-practices-java-azure/
- Spring Boot → Container Apps: https://learn.microsoft.com/en-us/training/modules/java-spring-on-azure-container-apps/
- Azure Well-Architected Framework: https://learn.microsoft.com/en-us/training/paths/azure-well-architected-framework/ · docs: https://learn.microsoft.com/en-us/azure/well-architected/

### Документация Azure для Java
- Azure for Java developers: https://learn.microsoft.com/en-us/azure/developer/java/
- Azure SDK for Java: https://learn.microsoft.com/en-us/azure/developer/java/sdk/
- Spring Cloud Azure: https://learn.microsoft.com/en-us/azure/developer/java/spring-framework/
- Java на Container Apps: https://learn.microsoft.com/en-us/azure/container-apps/java-overview
- Java на App Service: https://learn.microsoft.com/en-us/azure/app-service/configure-language-java-deploy-run
- Azure Functions Java: https://learn.microsoft.com/en-us/azure/azure-functions/functions-reference-java
- Контейнеризация Java: https://learn.microsoft.com/en-us/azure/developer/java/containers/overview
- Миграция Java: https://learn.microsoft.com/en-us/azure/developer/java/migration/
- AI для Java: https://learn.microsoft.com/en-us/azure/developer/java/ai/azure-ai-for-java-developers
- Microsoft Build of OpenJDK: https://learn.microsoft.com/en-us/java/openjdk/
- Azure Spring Apps retirement: https://learn.microsoft.com/en-us/azure/spring-apps/basic-standard/retirement-announcement

### Java и Spring
- dev.java: https://dev.java/learn/ · MOOC.fi: https://java-programming.mooc.fi/
- Spring Boot docs: https://docs.spring.io/spring-boot/ · Spring Guides: https://spring.io/guides · start.spring.io
- Spring Boot 4.0 Release Notes: https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Release-Notes
- Spring AI: https://docs.spring.io/spring-ai/reference/ · LangChain4j: https://docs.langchain4j.dev/
- Quarkus: https://quarkus.io/guides/ · Jakarta EE: https://jakarta.ee/learn/
- Testcontainers: https://testcontainers.com/guides/ · JUnit: https://docs.junit.org/

### Сообщество и видео
- Java at Microsoft (YouTube): https://www.youtube.com/@JavaAtMicrosoft
- Java and AI for Beginners: https://aka.ms/java-ai-beginners
- Microsoft for Java Developers (блог): https://devblogs.microsoft.com/java/
- Шаблоны azd для Java: https://azure.github.io/awesome-azd/?tags=java
