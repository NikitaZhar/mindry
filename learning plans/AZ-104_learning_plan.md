# Учебный план AZ-104: Microsoft Azure Administrator, от простого к сложному

> Составлен 29.11.2026. Основа плана: **официальный Skills Measured от 17 апреля 2026 г.** Это актуальная версия экзамена.
> Перед записью на экзамен проверьте [Study guide](https://learn.microsoft.com/en-us/credentials/certifications/resources/study-guides/az-104): Microsoft периодически обновляет перечень навыков.

---

## Содержание

- [Часть A. Анализ источников](#часть-a-анализ-источников)
  - [A.1 Что именно проверяет экзамен](#a1-что-именно-проверяет-экзамен)
  - [A.2 Сравнение ресурсов](#a2-сравнение-ресурсов)
  - [A.3 Пробелы в официальном self-paced курсе (важно)](#a3-пробелы-в-официальном-self-paced-курсе-важно)
  - [A.4 Почему порядок плана отличается от порядка экзамена](#a4-почему-порядок-плана-отличается-от-порядка-экзамена)
- [Часть B. Учебный план](#часть-b-учебный-план)
  - [Этап 0. Пререквизиты](#этап-0-пререквизиты-12-недели)
  - [Этап 1. Лабораторная среда и инструменты](#этап-1-лабораторная-среда-и-инструменты)
  - [Этап 2. Identity: Microsoft Entra ID](#этап-2-identity-microsoft-entra-id)
  - [Этап 3. Доступ и Governance](#этап-3-доступ-и-governance)
  - [Этап 4. Хранилище (Storage)](#этап-4-хранилище-storage)
  - [Этап 5. Виртуальные сети](#этап-5-виртуальные-сети)
  - [Этап 6. Виртуальные машины](#этап-6-виртуальные-машины)
  - [Этап 7. Infrastructure as Code: ARM и Bicep](#этап-7-infrastructure-as-code-arm-и-bicep)
  - [Этап 8. PaaS: App Service и контейнеры](#этап-8-paas-app-service-и-контейнеры)
  - [Этап 9. Мониторинг](#этап-9-мониторинг-azure-monitor-и-network-watcher)
  - [Этап 10. Backup и Disaster Recovery](#этап-10-backup-и-disaster-recovery)
  - [Этап 11. Capstone и подготовка к экзамену](#этап-11-capstone-и-подготовка-к-экзамену)
- [Часть C. Расписание и чек-лист](#часть-c-расписание-и-чек-лист)
- [Часть D. Сводный список ссылок](#часть-d-сводный-список-ссылок)

---

# Часть A. Анализ источников

## A.1 Что именно проверяет экзамен

Официальные домены (версия от 17.04.2026):

| # | Домен | Вес | Подразделы |
|---|---|---|---|
| 1 | Manage Azure identities and governance | 20–25% | Entra users & groups · Access to Azure resources (RBAC) · Subscriptions & governance |
| 2 | Implement and manage storage | 15–20% | Access to storage · Storage accounts · Azure Files & Blob |
| 3 | Deploy and manage Azure compute resources | 20–25% | ARM/Bicep · VMs · Containers (ACR, ACI, Container Apps) · App Service |
| 4 | Implement and manage virtual networking | 15–20% | VNets & peering & UDR · Secure access (NSG/ASG, Bastion, endpoints) · DNS & Load Balancer |
| 5 | Monitor and maintain Azure resources | 10–15% | Azure Monitor (metrics, logs, alerts, Insights, Network Watcher) · Backup & Site Recovery |

Формат: проходной балл 700/1000. Сертификат действует 1 год и продлевается бесплатным онлайн-ассессментом. Во время экзамена разрешено открывать Microsoft Learn, но времени на поиск мало: использовать его стоит только для проверки конкретных фактов.

- Exam page: https://learn.microsoft.com/en-us/credentials/certifications/exams/az-104/
- Study guide (полный Skills Measured): https://learn.microsoft.com/en-us/credentials/certifications/resources/study-guides/az-104
- Exam sandbox (интерфейс экзамена): https://aka.ms/examdemo
- Бесплатный Practice Assessment (новая версия): http://aka.ms/AZ104-PA

## A.2 Сравнение ресурсов

### Официальные бесплатные

| Ресурс | Формат | Покрытие экзамена | Сильные стороны | Слабые стороны |
|---|---|---|---|---|
| [MS Learn: 6 learning paths AZ-104](https://learn.microsoft.com/en-us/credentials/certifications/exams/az-104/#two-ways-to-prepare) | Текст + sandbox-упражнения | ~75–80% | Бесплатно, официально, совпадает с терминологией экзамена | Есть пробелы (см. A.3), часть модулей взята из AZ-900 и AZ-204 |
| [Instructor-led AZ-104T00](https://learn.microsoft.com/en-us/training/courses/az-104t00) | 4 дня с тренером | ~90% | Лабы и демо от тренера | Платно (через партнёров MS) |
| [Официальные лабы AZ-104 (GitHub)](https://microsoftlearning.github.io/AZ-104-MicrosoftAzureAdministrator/) | 14 пошаговых лаб + 11 демо | Практика по всем доменам | **Лучший бесплатный практикум**. На них ссылается и книга Packt | Нужна своя подписка; лабы рассчитаны на учебную среду |
| [Practice Assessment](http://aka.ms/AZ104-PA) | 50 вопросов | Все домены | Бесплатно, стиль вопросов близок к экзамену | Вопросов мало, повторяются |

### Видео

| Ресурс | Объём | Цена | Оценка |
|---|---|---|---|
| **John Savill: AZ-104 Study Cram v2** ([видео](https://www.youtube.com/watch?v=0Knf9nub4-k)) | ~4 ч | Бесплатно | Лучший обзор «всё в одном». Смотреть дважды: в начале как карту и перед экзаменом как повторение |
| **John Savill: AZ-104 Study List** (плейлист на [канале](https://www.youtube.com/@NTFAQGuy) / [onboardtoazure.com](https://onboardtoazure.com)) | ~20 ч | Бесплатно | Глубоко и технично, видео по каждому сервису. Новичку может быть тяжеловато |
| **freeCodeCamp / Andrew Brown (ExamPro)** ([статья + ссылка на видео](https://www.freecodecamp.org/news/azure-administrator-certification-az-104-pass-the-exam-with-this-free-11-hour-course/)) | ~11 ч | Бесплатно | Структурированный курс с follow-along. Местами устарел: есть термины Azure AD и нет Container Apps |
| **Microsoft Learn YouTube** ([канал](https://www.youtube.com/@MicrosoftLearn)) | — | Бесплатно | Официальные видео к курсу |
| **Scott Duffy: AZ-104 Complete Exam Prep** ([Udemy](https://www.udemy.com/course/70533-azure/)) | ~15 ч | ~$15–20 на распродаже | Самый популярный платный курс (~55 тыс. оценок, рейтинг 4.6), регулярно обновляется |
| **Alan Rodrigues: AZ-104** (Udemy) | ~30+ ч | Платно | Много практических демо, хорош для тех, кто учится руками |
| **Tim Warner: AZ-104 Crash Course** ([O'Reilly](https://oreilly.com/live-events/exam-az-104-microsoft-azure-administrator-crash-course/0636920094475)) | Live | Подписка O'Reilly | Хорошая стратегия сдачи экзамена |

### Книги

| Книга | Год | Плюсы | Минусы |
|---|---|---|---|
| **Donovan Kelly. *Exam Ref AZ-104 Microsoft Azure Administrator Certification and Beyond*, 3rd ed.** (Packt) ([O'Reilly](https://www.oreilly.com/library/view/exam-ref-az-104/9781805122852/), [Leanpub](https://leanpub.com/examrefaz-104microsoftazureadministratorcertificationandbeyond)) | 2025 | **Самая полная**: 22 главы с лабами (опираются на официальные лабы MS) + онлайн mock-экзамены и флэшкарты. Подробно разбирает Bicep, ACR, ExpressRoute/VPN | Местами шире, чем нужно для экзамена (AKS, Front Door) |
| **Charles Pluta. *Exam Ref AZ-104 Microsoft Azure Administrator*, 2nd ed.** (Microsoft Press) ([InformIT](https://www.informit.com/store/exam-ref-az-104-microsoft-azure-administrator-9780138345938)) | 2024 | Официальная серия Exam Ref, 384 стр., строго по доменам, много «what-if» сценариев | Рассчитана на опытных; мало пошаговой практики |
| Harshul Patel. *Exam Ref AZ-104*, 1st ed. (MS Press) | 2021 | — | **Устарела**, не использовать |

**Вывод:** основная книга — Kelly (3rd ed.), потому что её главы ложатся на этапы этого плана один к одному. Pluta — по желанию, для повторения по доменам.

### Практические тесты

| Ресурс | Оценка |
|---|---|
| [Tutorials Dojo AZ-104](https://portal.tutorialsdojo.com/?p=131581) | По отзывам один из самых близких к экзамену. Подробно объясняет ответы |
| [MeasureUp](https://www.measureup.com/) | Официальный партнёр Microsoft, дорого |
| Mock-экзамены из книги Kelly | Входят в покупку книги |
| [MS Practice Assessment](http://aka.ms/AZ104-PA) | Бесплатно, обязательно |

### Дополнительная практика (community)

- [azurecertprep.github.io: 28 challenges AZ-104](https://azurecertprep.github.io/docs/az-104/overview). Задания сопоставлены со Skills Measured от 17.04.2026 ([coverage matrix](https://azurecertprep.github.io/docs/az-104/coverage-matrix)) и даны в трёх вариантах: Portal, CLI и PowerShell.
- [Microsoft Applied Skills](https://learn.microsoft.com/en-us/credentials/browse/?credential_types=applied%20skills): короткие практические ассессменты по отдельным темам.

## A.3 Пробелы в официальном self-paced курсе (важно)

Я сравнил 6 learning paths MS Learn с актуальным Skills Measured. Следующие темы на экзамене есть, а в learning paths раскрыты слабо или отсутствуют. В плане ниже они закрыты документацией и лабами:

| Тема из Skills Measured | Чем закрыть |
|---|---|
| Bicep (modify, deploy, convert ARM→Bicep) | Learn path *Fundamentals of Bicep*, глава 11 Kelly |
| Azure Container Apps, Azure Container Registry | Лаба 09c, документация ACA/ACR |
| Management groups, Cost Management, budgets, Advisor | Docs + лаба 02a |
| Лицензии Entra, external users (B2B) | Docs Entra |
| Encryption at host, перенос VM между RG, подписками и регионами | Docs + глава 13 Kelly |
| Object replication, versioning, AzCopy, Storage Explorer | Docs + лаба 07 |
| Azure Bastion, private endpoints, service endpoints | Docs + модули Learn |
| Log queries (KQL), alert processing rules, Insights | Docs + модуль KQL |
| Backup vault (в отличие от Recovery Services vault), Site Recovery failover | Docs + лаба 10 |

## A.4 Почему порядок плана отличается от порядка экзамена

Экзамен перечисляет домены в порядке Identity → Storage → Compute → Network → Monitor. Для обучения этот порядок неудобен, поэтому в плане он изменён по зависимостям:

1. **Identity → RBAC → Governance.** Без понимания tenant, подписки и scope непонятно, «кто и где» что делает.
2. **Storage идёт до сетей.** Это простой, самодостаточный сервис, на котором удобно отработать ключи, SAS и RBAC.
3. **Сети идут до VM.** VM без VNet, NSG и публичного IP не создаётся, а проблемы с VM на практике чаще всего сетевые.
4. **ARM/Bicep — после того, как вы руками создали ресурсы.** Шаблон легче читать, когда понимаешь, что он описывает. Базовое знакомство с ARM будет раньше, в этапе 1.
5. **Мониторинг, Backup и DR — в конце.** Они опираются на VM, сети и хранилище одновременно.

---

# Часть B. Учебный план

**Обозначения:**
📘 теория (MS Learn) · 📄 документация · 🎬 видео · 📗 книга (Kelly 3rd ed. = **K**, Pluta 2nd ed. = **P**) · 🧪 лаба · ✅ проверь себя

---

## Этап 0. Пререквизиты (1–2 недели)

Цель: базовые понятия облака, сетей и командной строки. Если вы уже работали администратором Windows или Linux и сдавали AZ-900, этап можно пройти за 2–3 дня.

### 0.1 Облачные концепции и обзор Azure (уровень AZ-900)
- 📘 [Azure Fundamentals: Describe cloud concepts](https://learn.microsoft.com/en-us/training/paths/microsoft-azure-fundamentals-describe-cloud-concepts/)
- 📘 [Azure Fundamentals: Describe Azure architecture and services](https://learn.microsoft.com/en-us/training/paths/azure-fundamentals-describe-azure-architecture-services/)
- 📘 [Azure Fundamentals: Describe Azure management and governance](https://learn.microsoft.com/en-us/training/paths/describe-azure-management-governance/)
- 📘 [Describe the core architectural components of Azure](https://learn.microsoft.com/en-us/training/modules/describe-core-architectural-components-of-azure/): регионы, AZ, подписки, resource groups. Модуль входит и в путь AZ-104.
- ✅ Объясните разницу между IaaS, PaaS и SaaS; между регионом, availability zone и парой регионов; между tenant, management group, подпиской и resource group.

### 0.2 Основы сетей (обязательно, если нет опыта)
- IPv4, маски и CIDR (/16, /24, /27), частные диапазоны RFC 1918
- TCP/UDP, порты (22, 80, 443, 3389), NAT, маршрутизация, DNS (A, CNAME, MX, TXT)
- 📘 [Introduction to Azure Virtual Networks](https://learn.microsoft.com/en-us/training/modules/introduction-to-azure-virtual-networks/)
- ✅ Разбейте 10.0.0.0/16 на 4 подсети /24. Сколько адресов в /27 доступно в Azure? (Ответ: 27, потому что Azure резервирует 5 адресов в каждой подсети.)

### 0.3 Командная строка
- 📘 [Introduction to PowerShell](https://learn.microsoft.com/en-us/training/modules/introduction-to-powershell/)
- 📘 [Control Azure services with the CLI](https://learn.microsoft.com/en-us/training/modules/control-azure-services-with-cli/)
- 📘 [Automate Azure tasks using scripts with PowerShell](https://learn.microsoft.com/en-us/training/modules/automate-azure-tasks-with-powershell/)
- Основы Linux: ssh, базовые команды

### 0.4 Основы контейнеров (перед этапом 8)
- 📄 [Docker: Get started](https://docs.docker.com/get-started/): что такое образ, контейнер и registry
- 📗 K гл. 14 (раздел про Docker)

### 0.5 Быстрый обзор всего экзамена
- 🎬 [John Savill: AZ-104 Study Cram v2](https://www.youtube.com/watch?v=0Knf9nub4-k). Первый просмотр: не конспектируйте, просто постройте карту тем.

---

## Этап 1. Лабораторная среда и инструменты

### 1.1 Подписка и защита от расходов
- [Azure free account](https://azure.microsoft.com/free/): кредит на 30 дней + бесплатные сервисы на 12 месяцев. Дальше — Pay-As-You-Go.
- **Сразу создайте budget с alert** на небольшую сумму. Это одновременно и тема экзамена: 📄 [Tutorial: Create and manage budgets](https://learn.microsoft.com/en-us/azure/cost-management-billing/costs/tutorial-acm-create-budgets)
- Правило: каждая лаба — в отдельной resource group, после лабы её удаляют (`az group delete -n <rg> --yes --no-wait`).
- Выключайте VM (deallocate), не держите лишние VPN/Bastion/Application Gateway: это самые дорогие ресурсы в лабах.

### 1.2 Портал, Cloud Shell, CLI, PowerShell
- 📘 [Introduction to Azure Cloud Shell](https://learn.microsoft.com/en-us/training/modules/intro-to-azure-cloud-shell/) *(путь «Prerequisites for Azure administrators»)*
- Установите локально: [Azure CLI](https://learn.microsoft.com/en-us/cli/azure/install-azure-cli), [Az PowerShell](https://learn.microsoft.com/en-us/powershell/azure/install-azure-powershell), [VS Code](https://code.visualstudio.com/) с расширением Bicep, [Azure Storage Explorer](https://learn.microsoft.com/en-us/azure/vs-azure-tools-storage-manage-with-storage-explorer)

### 1.3 Первое знакомство с ARM
- 📘 [Deploy Azure infrastructure by using JSON ARM templates](https://learn.microsoft.com/en-us/training/modules/create-azure-resource-manager-template-vs-code/) *(путь «Prerequisites»)*
- Цель: понимать структуру `parameters` / `variables` / `resources` / `outputs`. Глубже разберёмся в этапе 7.

✅ Создайте resource group и storage account тремя способами: через портал, CLI и PowerShell. Затем удалите RG.

---

## Этап 2. Identity: Microsoft Entra ID
*Домен 1 · подраздел «Manage Microsoft Entra users and groups»*

### 2.1 Основы Entra ID
- 📘 [Understand Microsoft Entra ID](https://learn.microsoft.com/en-us/training/modules/understand-azure-active-directory/)
- 📄 [Microsoft Entra ID documentation](https://learn.microsoft.com/en-us/entra/identity/)
- 📗 K гл. 1 · P гл. 1
- Понятия: tenant, Entra ID vs AD DS, редакции (Free / P1 / P2), administrative units, роли Entra vs роли Azure RBAC

### 2.2 Пользователи и группы
**Skills:** create users and groups · manage user and group properties
- 📘 [Create, configure, and manage identities](https://learn.microsoft.com/en-us/training/modules/create-configure-manage-identities/)
- 📄 [Add or delete users](https://learn.microsoft.com/en-us/entra/fundamentals/how-to-create-delete-users)
- 📄 [Dynamic membership groups](https://learn.microsoft.com/en-us/entra/identity/users/groups-dynamic-membership)
- Темы: Security vs Microsoft 365 группы; Assigned vs Dynamic (нужен P1); bulk-операции через CSV; удаление и восстановление (30 дней)

### 2.3 Лицензии
**Skill:** manage licenses in Microsoft Entra ID
- 📄 [Group-based licensing](https://learn.microsoft.com/en-us/entra/identity/users/licensing-groups-assign)
- Нюанс: для назначения лицензии у пользователя должно быть заполнено Usage location.

### 2.4 Внешние пользователи (B2B)
**Skill:** manage external users
- 📄 [B2B collaboration overview](https://learn.microsoft.com/en-us/entra/external-id/what-is-b2b)
- 📄 [Add B2B collaboration users](https://learn.microsoft.com/en-us/entra/external-id/add-users-administrator)
- 📗 K гл. 2

### 2.5 Self-service password reset
**Skill:** configure SSPR
- 📘 [Allow users to reset their password with SSPR](https://learn.microsoft.com/en-us/training/modules/allow-users-reset-their-password/)
- 📄 [Tutorial: Enable SSPR](https://learn.microsoft.com/en-us/entra/identity/authentication/tutorial-enable-sspr)

### 2.6 Устройства (для практики, на экзамене редко)
- 📗 K гл. 2: Entra Join, registered devices

🧪 **Лаба 01:** [Manage Microsoft Entra ID Identities](https://microsoftlearning.github.io/AZ-104-MicrosoftAzureAdministrator/Instructions/Labs/LAB_01-Manage_Entra_ID_Identities.html)
🎬 Демо: [Administer Identity](https://microsoftlearning.github.io/AZ-104-MicrosoftAzureAdministrator/Instructions/Demos/01%20-%20Administer%20Identity.html)
✅ Создайте dynamic group по атрибуту `department`, назначьте ей лицензию, пригласите гостя, включите SSPR для одной группы.

---

## Этап 3. Доступ и Governance
*Домен 1 · подразделы «Manage access to Azure resources» и «Manage Azure subscriptions and governance»*

### 3.1 Иерархия управления
**Skills:** manage subscriptions · configure management groups · manage resource groups
- 📄 [Management groups overview](https://learn.microsoft.com/en-us/azure/governance/management-groups/overview)
- 📄 [Manage resource groups](https://learn.microsoft.com/en-us/azure/azure-resource-manager/management/manage-resource-groups-portal)
- 📄 [Move resources to a new resource group or subscription](https://learn.microsoft.com/en-us/azure/azure-resource-manager/management/move-resource-group-and-subscription)
- 📗 K гл. 3, 5 · P гл. 1
- Нюансы: ресурс принадлежит ровно одной RG; при переносе ресурса его регион не меняется; RG нельзя вложить в другую RG.

### 3.2 Azure RBAC
**Skills:** manage built-in roles · assign roles at different scopes · interpret access assignments
- 📘 [Secure your Azure resources with Azure RBAC](https://learn.microsoft.com/en-us/training/modules/secure-azure-resources-with-rbac/)
- 📄 [Built-in roles](https://learn.microsoft.com/en-us/azure/role-based-access-control/built-in-roles)
- 📄 [Understand scope](https://learn.microsoft.com/en-us/azure/role-based-access-control/scope-overview)
- 📄 [Check access for a user](https://learn.microsoft.com/en-us/azure/role-based-access-control/check-access)
- 📄 [Custom roles](https://learn.microsoft.com/en-us/azure/role-based-access-control/custom-roles)
- Ключевое: Owner, Contributor, Reader, User Access Administrator; наследование сверху вниз (MG → Sub → RG → ресурс); разница между `Actions` и `DataActions`; deny assignments.

### 3.3 Azure Policy
**Skill:** implement and manage Azure Policy
- 📘 [Azure Policy initiatives](https://learn.microsoft.com/en-us/training/modules/sovereignty-policy-initiatives/)
- 📄 [Azure Policy overview](https://learn.microsoft.com/en-us/azure/governance/policy/overview)
- 📄 [Policy effects](https://learn.microsoft.com/en-us/azure/governance/policy/concepts/effects) (Deny, Audit, Append, Modify, DeployIfNotExists)
- 📄 [Remediate non-compliant resources](https://learn.microsoft.com/en-us/azure/governance/policy/how-to/remediate-resources)
- 📗 K гл. 4
- Нюанс: Policy отвечает на вопрос «что можно создавать», RBAC — «кто может действовать». Это частая ловушка в вопросах.

### 3.4 Locks и tags
**Skills:** configure resource locks · apply and manage tags
- 📄 [Lock resources](https://learn.microsoft.com/en-us/azure/azure-resource-manager/management/lock-resources): CanNotDelete vs ReadOnly. ReadOnly ломает, например, листинг ключей storage account.
- 📄 [Use tags](https://learn.microsoft.com/en-us/azure/azure-resource-manager/management/tag-resources): теги **не наследуются** автоматически, для этого нужна Policy (Modify / inherit tag).

### 3.5 Управление затратами
**Skill:** manage costs by using alerts, budgets, and Azure Advisor recommendations
- 📄 [Cost Management: budgets](https://learn.microsoft.com/en-us/azure/cost-management-billing/costs/tutorial-acm-create-budgets)
- 📄 [Cost alerts](https://learn.microsoft.com/en-us/azure/cost-management-billing/costs/cost-mgt-alerts-monitor-usage-spending)
- 📄 [Azure Advisor overview](https://learn.microsoft.com/en-us/azure/advisor/advisor-overview)
- 📗 K гл. 5

🧪 **Лаба 02a:** [Manage Subscriptions and RBAC](https://microsoftlearning.github.io/AZ-104-MicrosoftAzureAdministrator/Instructions/Labs/LAB_02a_Manage_Subscriptions_and_RBAC_Entra.html)
🧪 **Лаба 02b:** [Manage Governance via Azure Policy](https://microsoftlearning.github.io/AZ-104-MicrosoftAzureAdministrator/Instructions/Labs/LAB_02b-Manage_Governance_via_Azure_Policy.html)
🎬 Демо: [Administer Governance and Compliance](https://microsoftlearning.github.io/AZ-104-MicrosoftAzureAdministrator/Instructions/Demos/02%20-%20Administer%20Governance%20and%20Compliance.html)
✅ Постройте иерархию MG → Sub → RG. Назначьте Reader на MG и Contributor на RG, проверьте effective access. Создайте Policy «Allowed locations» и Policy наследования тега, поставьте lock и попробуйте удалить ресурс.

---

## Этап 4. Хранилище (Storage)
*Домен 2 · все подразделы*

### 4.1 Storage accounts
**Skills:** create and configure storage accounts · configure redundancy · configure encryption
- 📘 [Configure storage accounts](https://learn.microsoft.com/en-us/training/modules/configure-storage-accounts/)
- 📄 [Storage account overview](https://learn.microsoft.com/en-us/azure/storage/common/storage-account-overview)
- 📄 [Redundancy](https://learn.microsoft.com/en-us/azure/storage/common/storage-redundancy): LRS / ZRS / GRS / RA-GRS / GZRS / RA-GZRS
- 📄 [Encryption (SSE, customer-managed keys)](https://learn.microsoft.com/en-us/azure/storage/common/storage-service-encryption)
- 📗 K гл. 6 · P гл. 2

### 4.2 Blob Storage
**Skills:** create container · storage tiers · soft delete · lifecycle management · versioning · object replication
- 📘 [Configure Azure Blob Storage](https://learn.microsoft.com/en-us/training/modules/configure-blob-storage/)
- 📄 [Access tiers (Hot / Cool / Cold / Archive)](https://learn.microsoft.com/en-us/azure/storage/blobs/access-tiers-overview)
- 📄 [Lifecycle management](https://learn.microsoft.com/en-us/azure/storage/blobs/lifecycle-management-overview)
- 📄 [Soft delete for blobs](https://learn.microsoft.com/en-us/azure/storage/blobs/soft-delete-blob-overview) · [for containers](https://learn.microsoft.com/en-us/azure/storage/blobs/soft-delete-container-overview)
- 📄 [Blob versioning](https://learn.microsoft.com/en-us/azure/storage/blobs/versioning-overview)
- 📄 [Object replication](https://learn.microsoft.com/en-us/azure/storage/blobs/object-replication-overview): требует versioning и change feed
- 📗 K гл. 7, 9

### 4.3 Azure Files
**Skills:** create file share · snapshots and soft delete for Files · identity-based access for Files
- 📘 [Configure Azure Files](https://learn.microsoft.com/en-us/training/modules/configure-azure-files-file-sync/)
- 📄 [Share snapshots](https://learn.microsoft.com/en-us/azure/storage/files/storage-snapshots-files)
- 📄 [Soft delete for file shares](https://learn.microsoft.com/en-us/azure/storage/files/storage-files-prevent-file-share-deletion)
- 📄 [Identity-based authentication for Azure Files](https://learn.microsoft.com/en-us/azure/storage/files/storage-files-active-directory-overview): AD DS, Entra Domain Services, Entra Kerberos
- 📄 [Azure File Sync](https://learn.microsoft.com/en-us/azure/storage/file-sync/file-sync-introduction): в текущем Skills Measured его нет, но он полезен на практике
- 📗 K гл. 7–9

### 4.4 Безопасность доступа к хранилищу
**Skills:** storage firewalls and VNets · SAS tokens · stored access policies · access keys
- 📘 [Configure Azure Storage security](https://learn.microsoft.com/en-us/training/modules/configure-storage-security/)
- 📄 [Storage firewall and virtual networks](https://learn.microsoft.com/en-us/azure/storage/common/storage-network-security)
- 📄 [SAS overview](https://learn.microsoft.com/en-us/azure/storage/common/storage-sas-overview): account / service / user delegation SAS
- 📄 [Stored access policy](https://learn.microsoft.com/en-us/rest/api/storageservices/define-stored-access-policy)
- 📄 [Manage access keys and rotation](https://learn.microsoft.com/en-us/azure/storage/common/storage-account-keys-manage)
- 📗 K гл. 8
- Нюанс: SAS, выпущенный на основе stored access policy, можно отозвать, изменив или удалив эту policy. SAS, подписанный ключом, отзывается только ротацией ключа.

### 4.5 Перенос данных
**Skill:** manage data by using Azure Storage Explorer and AzCopy
- 📄 [AzCopy v10](https://learn.microsoft.com/en-us/azure/storage/common/storage-use-azcopy-v10)
- 📄 [Storage Explorer](https://learn.microsoft.com/en-us/azure/vs-azure-tools-storage-manage-with-storage-explorer)
- 📄 [Azure Data Box](https://learn.microsoft.com/en-us/azure/databox/data-box-overview): знать, когда его выбирать (большие объёмы, офлайн-перенос)

🧪 **Лаба 07:** [Manage Azure Storage](https://microsoftlearning.github.io/AZ-104-MicrosoftAzureAdministrator/Instructions/Labs/LAB_07-Manage_Azure_Storage.html)
🎬 Демо: [Administer Azure Storage](https://microsoftlearning.github.io/AZ-104-MicrosoftAzureAdministrator/Instructions/Demos/07%20-%20Administer%20Azure%20Storage.html)
✅ Настройте lifecycle Hot → Cool (30 дней) → Archive (180 дней). Выпустите SAS через stored access policy и отзовите его. Скопируйте папку через AzCopy. Настройте object replication между двумя аккаунтами. Ограничьте доступ к аккаунту одной подсетью.

---

## Этап 5. Виртуальные сети
*Домен 4 · все подразделы*

### 5.1 VNet, подсети, публичные IP
**Skills:** create VNets and subnets · configure public IP addresses
- 📘 [Configure virtual networks](https://learn.microsoft.com/en-us/training/modules/configure-virtual-networks/)
- 📄 [Virtual Network overview](https://learn.microsoft.com/en-us/azure/virtual-network/virtual-networks-overview)
- 📄 [Public IP addresses](https://learn.microsoft.com/en-us/azure/virtual-network/ip-services/public-ip-addresses): Basic vs Standard SKU, static vs dynamic
- 📗 K гл. 16 · P гл. 4

### 5.2 NSG и ASG
**Skills:** create NSGs and ASGs · evaluate effective security rules
- 📘 [Configure network security groups](https://learn.microsoft.com/en-us/training/modules/configure-network-security-groups/)
- 📄 [NSG overview](https://learn.microsoft.com/en-us/azure/virtual-network/network-security-groups-overview)
- 📄 [How NSGs filter traffic (subnet + NIC)](https://learn.microsoft.com/en-us/azure/virtual-network/network-security-group-how-it-works)
- 📄 [Application security groups](https://learn.microsoft.com/en-us/azure/virtual-network/application-security-groups)
- 📗 K гл. 17
- ✅ Уметь посчитать итоговое правило для пары «NSG на подсети + NSG на NIC», учитывая приоритеты и направление трафика.

### 5.3 Peering и маршрутизация
**Skills:** VNet peering · user-defined routes
- 📘 [Configure Azure Virtual Network peering](https://learn.microsoft.com/en-us/training/modules/configure-vnet-peering/)
- 📘 [Manage and control traffic flow with routes](https://learn.microsoft.com/en-us/training/modules/control-network-traffic-flow-with-routes/)
- 📄 [Virtual network peering](https://learn.microsoft.com/en-us/azure/virtual-network/virtual-network-peering-overview): peering **нетранзитивен**; gateway transit
- 📄 [UDR / traffic routing](https://learn.microsoft.com/en-us/azure/virtual-network/virtual-networks-udr-overview): system routes, next hop types, NVA

### 5.4 Защищённый доступ к PaaS и VM
**Skills:** Azure Bastion · service endpoints · private endpoints
- 📘 [Introduction to Azure Bastion](https://learn.microsoft.com/en-us/training/modules/intro-to-azure-bastion/)
- 📄 [Azure Bastion](https://learn.microsoft.com/en-us/azure/bastion/bastion-overview): нужна подсеть `AzureBastionSubnet`
- 📄 [Service endpoints](https://learn.microsoft.com/en-us/azure/virtual-network/virtual-network-service-endpoints-overview)
- 📄 [Private endpoints](https://learn.microsoft.com/en-us/azure/private-link/private-endpoint-overview) + [DNS для private endpoint](https://learn.microsoft.com/en-us/azure/private-link/private-endpoint-dns)
- Нюанс: service endpoint оставляет у сервиса публичный IP, но трафик идёт через backbone Azure. Private endpoint даёт частный IP внутри вашей VNet.

### 5.5 DNS
**Skill:** configure Azure DNS
- 📘 [Host your domain on Azure DNS](https://learn.microsoft.com/en-us/training/modules/host-domain-azure-dns/)
- 📄 [Azure DNS](https://learn.microsoft.com/en-us/azure/dns/dns-overview) · [Private DNS zones](https://learn.microsoft.com/en-us/azure/dns/private-dns-overview) (virtual network links, auto-registration)

### 5.6 Балансировка нагрузки
**Skills:** internal or public load balancer · troubleshoot load balancing
- 📘 [Introduction to Azure Load Balancer](https://learn.microsoft.com/en-us/training/modules/intro-to-azure-load-balancer/)
- 📘 [Introduction to Azure Application Gateway](https://learn.microsoft.com/en-us/training/modules/intro-to-azure-application-gateway/)
- 📄 [Load Balancer overview](https://learn.microsoft.com/en-us/azure/load-balancer/load-balancer-overview): SKU, health probes, rules, NAT rules
- 📄 [Troubleshoot Load Balancer](https://learn.microsoft.com/en-us/azure/load-balancer/load-balancer-troubleshoot)
- 📗 K гл. 18
- Нюанс: Load Balancer работает на L4 (TCP/UDP), Application Gateway — на L7 (HTTP, path-based routing, WAF).

### 5.7 Диагностика сетей
**Skill:** troubleshoot network connectivity
- 📘 [Introduction to Azure Network Watcher](https://learn.microsoft.com/en-us/training/modules/intro-to-azure-network-watcher/)
- 📄 [IP flow verify](https://learn.microsoft.com/en-us/azure/network-watcher/ip-flow-verify-overview) · [Next hop](https://learn.microsoft.com/en-us/azure/network-watcher/next-hop-overview) · [Effective security rules](https://learn.microsoft.com/en-us/azure/network-watcher/effective-security-rules-overview)

### 5.8 За рамками экзамена, но полезно на практике
- VPN Gateway, ExpressRoute, Virtual WAN, Azure Firewall: 📗 K гл. 17, 19

🧪 **Лаба 04:** [Implement Virtual Networking](https://microsoftlearning.github.io/AZ-104-MicrosoftAzureAdministrator/Instructions/Labs/LAB_04-Implement_Virtual_Networking.html)
🧪 **Лаба 05:** [Implement Intersite Connectivity](https://microsoftlearning.github.io/AZ-104-MicrosoftAzureAdministrator/Instructions/Labs/LAB_05-Implement_Intersite_Connectivity.html)
🧪 **Лаба 06:** [Implement Network Traffic Management](https://microsoftlearning.github.io/AZ-104-MicrosoftAzureAdministrator/Instructions/Labs/LAB_06-Implement_Network_Traffic_Management.html) *(лучше делать после этапа 6, в ней нужны VM)*
🎬 Демо: [04](https://microsoftlearning.github.io/AZ-104-MicrosoftAzureAdministrator/Instructions/Demos/04%20-%20Administer%20Virtual%20Networking.html) · [05](https://microsoftlearning.github.io/AZ-104-MicrosoftAzureAdministrator/Instructions/Demos/05%20-%20Administer%20Intersite%20Connectivity.html) · [06](https://microsoftlearning.github.io/AZ-104-MicrosoftAzureAdministrator/Instructions/Demos/06%20-%20Administer%20Network%20Traffic%20Management.html)
✅ Постройте hub-spoke из 3 VNet с peering и пустите трафик между spoke через NVA с помощью UDR. Подключите storage account через private endpoint с private DNS zone.

---

## Этап 6. Виртуальные машины
*Домен 3 · подраздел «Create and configure virtual machines»*

### 6.1 Создание VM, размеры и диски
**Skills:** create a VM · manage VM sizes · manage VM disks
- 📘 [Introduction to Azure virtual machines](https://learn.microsoft.com/en-us/training/modules/intro-to-azure-virtual-machines/)
- 📄 [VM sizes](https://learn.microsoft.com/en-us/azure/virtual-machines/sizes) · [Resize a VM](https://learn.microsoft.com/en-us/azure/virtual-machines/resize-vm)
- 📄 [Managed disks overview](https://learn.microsoft.com/en-us/azure/virtual-machines/managed-disks-overview): типы дисков, расширение, подключение data disk
- 📄 [VM extensions](https://learn.microsoft.com/en-us/azure/virtual-machines/extensions/overview) (Custom Script Extension)
- 📗 K гл. 12, 13 · P гл. 3

### 6.2 Шифрование
**Skill:** configure encryption at host
- 📄 [Disk encryption overview (SSE, encryption at host, ADE, confidential)](https://learn.microsoft.com/en-us/azure/virtual-machines/disk-encryption-overview)
- 📄 [Enable encryption at host (portal)](https://learn.microsoft.com/en-us/azure/virtual-machines/disks-enable-host-based-encryption-portal): сначала нужно зарегистрировать feature в подписке

### 6.3 Перенос VM
**Skill:** move a VM to another resource group, subscription, or region
- 📄 [Move resources between RG or subscription](https://learn.microsoft.com/en-us/azure/azure-resource-manager/management/move-resource-group-and-subscription)
- 📄 [Azure Resource Mover (между регионами)](https://learn.microsoft.com/en-us/azure/resource-mover/overview)

### 6.4 Высокая доступность и масштабирование
**Skills:** availability zones and availability sets · VM Scale Sets
- 📘 [Configure virtual machine availability](https://learn.microsoft.com/en-us/training/modules/configure-virtual-machine-availability/)
- 📄 [Availability options for VMs](https://learn.microsoft.com/en-us/azure/virtual-machines/availability): fault/update domains, SLA
- 📄 [VM Scale Sets](https://learn.microsoft.com/en-us/azure/virtual-machine-scale-sets/overview): Uniform vs Flexible, autoscale
- Нюанс: availability set и зону задают **только при создании** VM.

🧪 **Лаба 08:** [Manage Virtual Machines](https://microsoftlearning.github.io/AZ-104-MicrosoftAzureAdministrator/Instructions/Labs/LAB_08-Manage_Virtual_Machines.html)
🧪 Затем вернитесь к **лабе 06** (Load Balancer и Application Gateway перед VM).
🎬 Демо: [Administer Azure Virtual Machines](https://microsoftlearning.github.io/AZ-104-MicrosoftAzureAdministrator/Instructions/Demos/08%20-%20Administer%20Azure%20Virtual%20Machines.html)
✅ Разверните 2 VM в разных зонах за Standard Load Balancer. Сделайте resize, добавьте и расширьте data disk. Создайте VMSS с autoscale по CPU. Перенесите VM в другую RG.

---

## Этап 7. Infrastructure as Code: ARM и Bicep
*Домен 3 · подраздел «Automate deployment of resources by using ARM templates or Bicep files»*

### 7.1 ARM templates (углублённо)
**Skills:** interpret · modify · deploy · export
- 📄 [ARM templates overview](https://learn.microsoft.com/en-us/azure/azure-resource-manager/templates/overview)
- 📄 [Template structure and syntax](https://learn.microsoft.com/en-us/azure/azure-resource-manager/templates/syntax)
- 📄 [Export template (portal)](https://learn.microsoft.com/en-us/azure/azure-resource-manager/templates/export-template-portal)
- 📄 [Deployment modes: Incremental vs Complete](https://learn.microsoft.com/en-us/azure/azure-resource-manager/templates/deployment-modes)
- 📄 [Azure Quickstart Templates](https://learn.microsoft.com/en-us/samples/browse/?expanded=azure&products=azure-resource-manager)
- 📗 K гл. 10

### 7.2 Bicep
**Skills:** modify an existing Bicep file · deploy · convert ARM → Bicep
- 📘 [Learning path: Fundamentals of Bicep](https://learn.microsoft.com/en-us/training/paths/fundamentals-bicep/)
- 📘 [Build your first Bicep template](https://learn.microsoft.com/en-us/training/modules/build-first-bicep-template/)
- 📄 [Bicep overview](https://learn.microsoft.com/en-us/azure/azure-resource-manager/bicep/overview)
- 📄 [Decompile ARM JSON to Bicep](https://learn.microsoft.com/en-us/azure/azure-resource-manager/bicep/decompile) (`az bicep decompile`)
- 📗 K гл. 11

🧪 **Лаба 03:** [Manage Azure resources by using ARM Templates](https://microsoftlearning.github.io/AZ-104-MicrosoftAzureAdministrator/Instructions/Labs/LAB_03b-Manage_Azure_Resources_by_Using_ARM_Templates.html)
🎬 Демо: [Administer Azure Resources](https://microsoftlearning.github.io/AZ-104-MicrosoftAzureAdministrator/Instructions/Demos/03%20-%20Administer%20Azure%20Resources.html)
✅ Экспортируйте RG из этапа 6 в ARM-шаблон, сконвертируйте его в Bicep, добавьте параметр и `for`-цикл и разверните в новую RG. На экзамене часто просят дописать строку в шаблон или найти в нём ошибку.

---

## Этап 8. PaaS: App Service и контейнеры
*Домен 3 · подразделы «Provision and manage containers» и «Create and configure Azure App Service»*

### 8.1 App Service plans
**Skills:** provision an App Service plan · configure scaling
- 📘 [Configure Azure App Service plans](https://learn.microsoft.com/en-us/training/modules/configure-app-service-plans/)
- 📄 [App Service plans](https://learn.microsoft.com/en-us/azure/app-service/overview-hosting-plans) · [Scale up](https://learn.microsoft.com/en-us/azure/app-service/manage-scale-up) · [Autoscale](https://learn.microsoft.com/en-us/azure/azure-monitor/autoscale/autoscale-get-started)

### 8.2 App Service
**Skills:** create · TLS/certificates · custom DNS · backup · networking · deployment slots
- 📘 [Configure Azure App Service](https://learn.microsoft.com/en-us/training/modules/configure-azure-app-services/)
- 📄 [Deployment slots](https://learn.microsoft.com/en-us/azure/app-service/deploy-staging-slots): swap, slot settings
- 📄 [Custom domain](https://learn.microsoft.com/en-us/azure/app-service/app-service-web-tutorial-custom-domain)
- 📄 [TLS/SSL certificates](https://learn.microsoft.com/en-us/azure/app-service/configure-ssl-certificate)
- 📄 [Backup and restore](https://learn.microsoft.com/en-us/azure/app-service/manage-backup)
- 📄 [Networking features (VNet integration, access restrictions, private endpoint)](https://learn.microsoft.com/en-us/azure/app-service/networking-features)
- 📗 K гл. 15
- Нюанс: какой уровень плана нужен для slots, autoscale, custom domain и TLS. Это частый вопрос.

### 8.3 Azure Container Registry
**Skill:** create and manage an ACR
- 📄 [ACR introduction](https://learn.microsoft.com/en-us/azure/container-registry/container-registry-intro) · [Quickstart (portal)](https://learn.microsoft.com/en-us/azure/container-registry/container-registry-get-started-portal)

### 8.4 Azure Container Instances
**Skills:** provision a container by using ACI · sizing and scaling
- 📘 [Configure Azure Container Instances](https://learn.microsoft.com/en-us/training/modules/configure-azure-container-instances/)
- 📄 [ACI documentation](https://learn.microsoft.com/en-us/azure/container-instances/) · [container groups](https://learn.microsoft.com/en-us/azure/container-instances/container-instances-container-groups)

### 8.5 Azure Container Apps
**Skills:** provision a container by using Container Apps · sizing and scaling
- 📄 [Container Apps overview](https://learn.microsoft.com/en-us/azure/container-apps/overview)
- 📄 [Scaling rules in Container Apps](https://learn.microsoft.com/en-us/azure/container-apps/scale-app)
- 📗 K гл. 14
- Нюанс: ACI — один контейнер или группа «как есть», без оркестрации. Container Apps — serverless-оркестрация с масштабированием до нуля и ревизиями.

🧪 **Лаба 09a:** [Implement Web Apps](https://microsoftlearning.github.io/AZ-104-MicrosoftAzureAdministrator/Instructions/Labs/LAB_09a-Implement_Web_Apps.html)
🧪 **Лаба 09b:** [Implement Azure Container Instances](https://microsoftlearning.github.io/AZ-104-MicrosoftAzureAdministrator/Instructions/Labs/LAB_09b-Implement_Azure_Container_Instances.html)
🧪 **Лаба 09c:** [Implement Azure Container Apps](https://microsoftlearning.github.io/AZ-104-MicrosoftAzureAdministrator/Instructions/Labs/LAB_09c-Implement-Azure-Container-Apps.html)
🎬 Демо: [Administer PaaS Compute Options](https://microsoftlearning.github.io/AZ-104-MicrosoftAzureAdministrator/Instructions/Demos/09%20-%20Administer%20PaaS%20Compute%20Options.html)
✅ Создайте Web App со staging slot и сделайте swap, настройте autoscale плана. Соберите образ в ACR и запустите его в ACI и в Container Apps со scale rule по HTTP.

---

## Этап 9. Мониторинг: Azure Monitor и Network Watcher
*Домен 5 · подраздел «Monitor resources in Azure»*

### 9.1 Метрики и логи
**Skills:** interpret metrics · configure log settings
- 📘 [Monitor your Azure VMs with Azure Monitor](https://learn.microsoft.com/en-us/training/modules/monitor-azure-vm-using-diagnostic-data/)
- 📄 [Azure Monitor overview](https://learn.microsoft.com/en-us/azure/azure-monitor/overview)
- 📄 [Diagnostic settings](https://learn.microsoft.com/en-us/azure/azure-monitor/essentials/diagnostic-settings)
- 📄 [Activity log](https://learn.microsoft.com/en-us/azure/azure-monitor/essentials/activity-log)
- 📄 [Data collection rules / Azure Monitor Agent](https://learn.microsoft.com/en-us/azure/azure-monitor/agents/azure-monitor-agent-overview)
- 📗 K гл. 21 · P гл. 5

### 9.2 Запросы к логам (KQL)
**Skill:** query and analyze logs
- 📘 [Write your first query with Kusto Query Language](https://learn.microsoft.com/en-us/training/modules/write-first-query-kusto-query-language/)
- 📄 [Log Analytics tutorial](https://learn.microsoft.com/en-us/azure/azure-monitor/logs/log-analytics-tutorial)
- Минимум, который нужно знать: `where`, `summarize`, `count()`, `bin()`, `project`, `order by`, `render`

### 9.3 Alerts
**Skills:** alert rules · action groups · alert processing rules
- 📄 [Alerts overview](https://learn.microsoft.com/en-us/azure/azure-monitor/alerts/alerts-overview)
- 📄 [Action groups](https://learn.microsoft.com/en-us/azure/azure-monitor/alerts/action-groups)
- 📄 [Alert processing rules](https://learn.microsoft.com/en-us/azure/azure-monitor/alerts/alerts-processing-rules): подавление алертов, например на время обслуживания

### 9.4 Insights
**Skill:** monitoring of VMs, storage accounts, and networks by using Insights
- 📄 [VM insights](https://learn.microsoft.com/en-us/azure/azure-monitor/vm/vminsights-overview)
- 📄 [Storage insights](https://learn.microsoft.com/en-us/azure/storage/common/storage-insights-overview)
- 📄 [Network insights](https://learn.microsoft.com/en-us/azure/network-watcher/network-insights-overview)

### 9.5 Network Watcher и Connection Monitor
**Skill:** use Azure Network Watcher and Connection monitor
- 📄 [Network Watcher overview](https://learn.microsoft.com/en-us/azure/network-watcher/network-watcher-overview)
- 📄 [Connection monitor](https://learn.microsoft.com/en-us/azure/network-watcher/connection-monitor-overview)
- 📄 [Flow logs](https://learn.microsoft.com/en-us/azure/network-watcher/vnet-flow-logs-overview)
- 📗 K гл. 20

🧪 **Лаба 11:** [Implement Monitoring](https://microsoftlearning.github.io/AZ-104-MicrosoftAzureAdministrator/Instructions/Labs/LAB_11-Implement_Monitoring.html)
🎬 Демо: [Administer Monitoring](https://microsoftlearning.github.io/AZ-104-MicrosoftAzureAdministrator/Instructions/Demos/11%20-%20Administer%20Monitoring.html)
✅ Отправьте диагностику VM и storage в Log Analytics. Напишите KQL-запрос «топ-5 VM по CPU за 24 ч». Создайте alert с action group (email) и processing rule, которое глушит его ночью. Настройте Connection Monitor между двумя VM.

---

## Этап 10. Backup и Disaster Recovery
*Домен 5 · подраздел «Implement backup and recovery»* — самая сложная интеграционная тема

### 10.1 Хранилища: Recovery Services vault и Backup vault
**Skills:** create a Recovery Services vault · create an Azure Backup vault
- 📘 [Introduction to Azure Backup](https://learn.microsoft.com/en-us/training/modules/intro-to-azure-backup/)
- 📄 [Recovery Services vault overview](https://learn.microsoft.com/en-us/azure/backup/backup-azure-recovery-services-vault-overview)
- 📄 [Backup vault overview](https://learn.microsoft.com/en-us/azure/backup/backup-vault-overview)
- 📄 [Support matrix: какие workload идут в какой vault](https://learn.microsoft.com/en-us/azure/backup/backup-support-matrix)
- Нюанс: VM, Azure Files и SQL в VM бэкапятся в Recovery Services vault. Blobs, managed disks, PostgreSQL и AKS — в Backup vault.

### 10.2 Политики, бэкап и восстановление
**Skills:** backup policy · backup and restore operations
- 📘 [Protect your virtual machines by using Azure Backup](https://learn.microsoft.com/en-us/training/modules/protect-virtual-machines-with-azure-backup/)
- 📄 [Back up an Azure VM](https://learn.microsoft.com/en-us/azure/backup/backup-azure-arm-vms-prepare)
- 📄 [Restore VMs](https://learn.microsoft.com/en-us/azure/backup/backup-azure-arm-restore-vms) (create new / replace disk / file recovery)
- 📄 [Back up Azure Files](https://learn.microsoft.com/en-us/azure/backup/backup-afs)
- 📄 [Back up blobs (operational / vaulted)](https://learn.microsoft.com/en-us/azure/backup/blob-backup-overview)
- 📗 K гл. 22

### 10.3 Azure Site Recovery
**Skills:** configure Site Recovery for Azure resources · perform a failover to a secondary region
- 📄 [Site Recovery overview](https://learn.microsoft.com/en-us/azure/site-recovery/site-recovery-overview)
- 📄 [Tutorial: Enable replication Azure-to-Azure](https://learn.microsoft.com/en-us/azure/site-recovery/azure-to-azure-tutorial-enable-replication)
- 📄 [Tutorial: Failover and failback](https://learn.microsoft.com/en-us/azure/site-recovery/azure-to-azure-tutorial-failover-failback)
- Нюансы: test failover vs planned/unplanned failover; recovery plans; vault создаётся во **вторичном** регионе.

### 10.4 Отчёты и алерты
**Skill:** configure and interpret reports and alerts for backups
- 📄 [Configure Backup reports](https://learn.microsoft.com/en-us/azure/backup/configure-reports)
- 📄 [Monitoring and alerts for Azure Backup](https://learn.microsoft.com/en-us/azure/backup/backup-azure-monitoring-alerts)
- 📄 [Business continuity center](https://learn.microsoft.com/en-us/azure/business-continuity-center/business-continuity-center-overview)

🧪 **Лаба 10:** [Implement Data Protection](https://microsoftlearning.github.io/AZ-104-MicrosoftAzureAdministrator/Instructions/Labs/LAB_10-Implement_Data_Protection.html)
🎬 Демо: [Administer Data Protection](https://microsoftlearning.github.io/AZ-104-MicrosoftAzureAdministrator/Instructions/Demos/10%20-%20Administer%20Data%20Protection.html)
✅ Забэкапьте VM, восстановите один файл и затем всю VM. Настройте репликацию VM в другой регион через ASR и сделайте test failover. Включите backup reports в Log Analytics.

---

## Этап 11. Capstone и подготовка к экзамену

### 11.1 Capstone: собрать среду с нуля (своими силами, без инструкции)
Сценарий: «небольшая компания переезжает в Azure».
1. Иерархия MG и подписок, RBAC для трёх ролей (админ, разработчик, аудитор), Policy: allowed locations + обязательный тег.
2. Hub-spoke сеть, Bastion в hub, NSG/ASG, UDR, private DNS.
3. Storage с private endpoint, lifecycle и soft delete; file share с snapshots.
4. Web-tier: VMSS за Load Balancer (или App Service со slots); всё описано на Bicep.
5. Container App, который тянет образ из ACR.
6. Azure Monitor: Log Analytics, alerts, action group, workbook.
7. Backup для VM и Files, ASR для одной VM, budget и Advisor.
- 🧪 Альтернатива — готовый сценарий: [azurecertprep Capstone Challenge 16](https://azurecertprep.github.io/docs/az-104/capstone/challenge-16)

### 11.2 Практические тесты
1. [MS Practice Assessment](http://aka.ms/AZ104-PA): стабильно ≥ 85%.
2. [Tutorials Dojo AZ-104](https://portal.tutorialsdojo.com/?p=131581) или mock-экзамены из книги Kelly: стабильно ≥ 80% в режиме экзамена.
3. Каждую ошибку разбирайте по документации, а не заучивайте ответ.

### 11.3 Финальное повторение (последняя неделя)
- 🎬 [John Savill Study Cram v2](https://www.youtube.com/watch?v=0Knf9nub4-k), повторный просмотр
- 📗 Pluta (Exam Ref): по главе на домен, фокус на сценариях «what-if»
- Пройдитесь по Study guide построчно и отметьте каждый навык: «могу сделать руками» / «знаю теорию» / «не знаю»
- [Exam sandbox](https://aka.ms/examdemo): типы вопросов (case study, drag-and-drop, yes/no-серии без возврата)
- Потренируйтесь быстро находить нужную страницу на learn.microsoft.com: на экзамене это разрешено

---

# Часть C. Расписание и чек-лист

Ориентир: **10–12 недель по 8–10 часов в неделю** (при опыте админа — 6–8 недель).

| Неделя | Этап | Лабы MS |
|---|---|---|
| 1 | 0. Пререквизиты + Savill Cram (обзор) | — |
| 2 | 1. Среда, CLI/PS, ARM-базы · 2. Entra ID | Lab 01 |
| 3 | 3. RBAC и Governance | Lab 02a, 02b |
| 4 | 4. Storage | Lab 07 |
| 5–6 | 5. Сети | Lab 04, 05 |
| 7 | 6. VM, HA, VMSS | Lab 08, Lab 06 |
| 8 | 7. ARM/Bicep | Lab 03 |
| 9 | 8. App Service и контейнеры | Lab 09a, 09b, 09c |
| 10 | 9. Мониторинг | Lab 11 |
| 11 | 10. Backup и ASR | Lab 10 |
| 12 | 11. Capstone + практические тесты + повторение | все |

### Чек-лист готовности
- [ ] Все 14 официальных лаб выполнены
- [ ] Каждый пункт Study guide отмечен «могу сделать руками»
- [ ] Capstone собран без инструкции
- [ ] MS Practice Assessment ≥ 85% три раза подряд
- [ ] Сторонний тест (TD или Kelly) ≥ 80%
- [ ] Могу прочитать и поправить ARM/Bicep-шаблон без IDE
- [ ] Знаю «ловушки»: нетранзитивный peering, ненаследуемые теги, ReadOnly lock, NSG subnet+NIC, AZ/availability set задаются только при создании, тип vault для каждого workload

---

# Часть D. Сводный список ссылок

### Официальное: экзамен
- Exam page: https://learn.microsoft.com/en-us/credentials/certifications/exams/az-104/
- Study guide: https://learn.microsoft.com/en-us/credentials/certifications/resources/study-guides/az-104
- Practice Assessment: http://aka.ms/AZ104-PA
- Exam sandbox: https://aka.ms/examdemo
- Продление сертификата: https://learn.microsoft.com/en-us/credentials/certifications/renew-your-microsoft-certification
- Instructor-led AZ-104T00: https://learn.microsoft.com/en-us/training/courses/az-104t00

### MS Learn: 6 learning paths AZ-104
1. Prerequisites for Azure administrators: https://learn.microsoft.com/en-us/training/paths/az-104-administrator-prerequisites/
2. Manage identities and governance: https://learn.microsoft.com/en-us/training/paths/az-104-manage-identities-governance/
3. Configure and manage virtual networks: https://learn.microsoft.com/en-us/training/paths/az-104-manage-virtual-networks/
4. Implement and manage storage: https://learn.microsoft.com/en-us/training/paths/az-104-manage-storage/
5. Deploy and manage compute resources: https://learn.microsoft.com/en-us/training/paths/az-104-manage-compute-resources/
6. Monitor and back up resources: https://learn.microsoft.com/en-us/training/paths/az-104-monitor-backup-resources/

### Лабы
- Официальные лабы и демо: https://microsoftlearning.github.io/AZ-104-MicrosoftAzureAdministrator/
- Репозиторий лаб (файлы): https://github.com/MicrosoftLearning/AZ-104-MicrosoftAzureAdministrator
- Лабы к книге Kelly: https://github.com/PacktPublishing/AZ-104-Microsoft-Azure-Administrator-Certification-and-Beyond-3rd-Edition
- Community challenges (28 шт.): https://azurecertprep.github.io/docs/az-104/overview

### Видео
- John Savill Study Cram v2: https://www.youtube.com/watch?v=0Knf9nub4-k
- John Savill канал / Study List: https://www.youtube.com/@NTFAQGuy · https://onboardtoazure.com
- freeCodeCamp AZ-104 (11 ч): https://www.freecodecamp.org/news/azure-administrator-certification-az-104-pass-the-exam-with-this-free-11-hour-course/
- Microsoft Learn YouTube: https://www.youtube.com/@MicrosoftLearn
- Scott Duffy (Udemy): https://www.udemy.com/course/70533-azure/

### Книги
- Kelly, Exam Ref AZ-104 … and Beyond, 3rd ed.: https://www.oreilly.com/library/view/exam-ref-az-104/9781805122852/
- Pluta, Exam Ref AZ-104, 2nd ed.: https://www.informit.com/store/exam-ref-az-104-microsoft-azure-administrator-9780138345938

### Практические тесты
- Tutorials Dojo: https://portal.tutorialsdojo.com/?p=131581
- MeasureUp: https://www.measureup.com/

### Документация (корневые разделы)
- Azure docs: https://learn.microsoft.com/en-us/azure/
- Entra ID: https://learn.microsoft.com/en-us/entra/identity/
- Azure Policy: https://learn.microsoft.com/en-us/azure/governance/policy/
- Storage: https://learn.microsoft.com/en-us/azure/storage/
- ARM templates: https://learn.microsoft.com/en-us/azure/azure-resource-manager/templates/
- Bicep: https://learn.microsoft.com/en-us/azure/azure-resource-manager/bicep/
- Virtual Network: https://learn.microsoft.com/en-us/azure/virtual-network/
- App Service: https://learn.microsoft.com/en-us/azure/app-service/
- Container Instances: https://learn.microsoft.com/en-us/azure/container-instances/
- Container Apps: https://learn.microsoft.com/en-us/azure/container-apps/
- Azure Monitor: https://learn.microsoft.com/en-us/azure/azure-monitor/
- Network Watcher: https://learn.microsoft.com/en-us/azure/network-watcher/
- Azure Backup: https://learn.microsoft.com/en-us/azure/backup/
- Site Recovery: https://learn.microsoft.com/en-us/azure/site-recovery/
