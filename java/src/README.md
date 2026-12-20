# Объектно-ориентированная система с постоянным хранилищем СУБД (КТ3–КТ4)

---

## 1. Стек технологий и версии зависимостей

* **Язык программирования:** Java 21 (LTS)
* **Реляционная СУБД:** PostgreSQL 17
* **Инструмент сборки:** Apache Maven 3.9+
* **Фреймворк и зависимости (`pom.xml`):**
  * **Spring Boot Data JPA (`spring-boot-starter-data-jpa 3.2.5`)** — репозитории `JpaRepository`, ORM Hibernate 6, пул соединений HikariCP и декларативные транзакции `@Transactional`.
  * **PostgreSQL JDBC Driver (`org.postgresql:postgresql`)** — драйвер подключения к СУБД PostgreSQL.
  * **Project Lombok (`org.projectlombok:lombok`)** — генерация геттеров, сеттеров и конструкторов (`@Getter`, `@Setter`, `@RequiredArgsConstructor`).
  * **Spring Boot Test + JUnit 5 (`spring-boot-starter-test`)** — интеграционные, граничные и негативные автотесты (`@SpringBootTest`, `@Sql`).

---

## 2. Архитектура и структура каталога `java/src`

```text
java/src/
├── main/
│   ├── app/
│   │   └── Main.java                        # Точка входа (@SpringBootApplication)
│   ├── model/                               # JPA-сущности (@Entity) и предметные алгоритмы
│   │   ├── Hall.java                        # Таблица hall
│   │   ├── Projector.java                   # Таблица projector + Алгоритм 4 (checkProjectorsReadiness)
│   │   ├── MediaProgram.java                # Таблица media_program + Алгоритм 3 (validateMediaPackage)
│   │   ├── ShowSession.java                 # Таблица show_session + Алгоритм 2 (analyzeSessionTelemetry)
│   │   ├── SessionProjector.java            # Связующая таблица session_projector (M:N)
│   │   ├── TelemetryIncident.java           # Таблица telemetry_incident
│   │   ├── CalibrationProfile.java          # Таблица calibration_profile + Алгоритм 1 (verifyClusterCalibration)
│   │   ├── CalibrationGridPoint.java        # Таблица calibration_grid_point
│   │   ├── Employee.java                    # Базовая сущность employee (@Inheritance SINGLE_TABLE)
│   │   ├── Operator.java                    # Роль operator
│   │   ├── Engineer.java                    # Роль engineer
│   │   └── ContentManager.java              # Роль content_manager
│   ├── repository/                          # Интерфейсы Spring Data JPA (JpaRepository)
│   │   ├── HallRepository.java
│   │   ├── ProjectorRepository.java
│   │   ├── MediaProgramRepository.java
│   │   ├── EmployeeRepository.java
│   │   ├── CalibrationProfileRepository.java
│   │   ├── ShowSessionRepository.java
│   │   ├── SessionProjectorRepository.java
│   │   └── TelemetryIncidentRepository.java
│   └── service/
│       ├── PlanetariumService.java          # Бизнес-операции с БД (@Service, @Transactional)
│       ├── CalibrationRule.java             # Интерфейс стратегии расчёта зоны сшивки
│       ├── StandardBlendRuleImpl.java       # Стандартная стратегия сшивки
│       └── StrictBlendRuleImpl.java         # Прецизионная стратегия сшивки
├── resources/
│   └── application.properties               # Параметры подключения к PostgreSQL (через переменные окружения)
├── test/
│   └── PlanetariumSystemTest.java           # 12 автотестов JUnit 5 с генерацией таблицы протокола
├── pom.xml                                  # Конфигурация Maven (Spring Boot 3.2.5)
└── README.md                                # Руководство по развёртыванию, запуску и тестированию
```

---

## 3. Развёртывание базы данных PostgreSQL и настройка подключения

### Шаг 1. Создание базы данных и загрузка схемы с демонстрационными данными
```bash
psql -U postgres -c "CREATE DATABASE dome_planetarium ENCODING 'UTF8';"
psql -U postgres -d dome_planetarium -f db/schema.sql
psql -U postgres -d dome_planetarium -f db/seed.sql
```

### Шаг 2. Передача параметров подключения без хранения секретов в коде
В [`resources/application.properties`](resources/application.properties) настройки считываются из переменных окружения (`DB_URL`, `DB_USER`, `DB_PASSWORD`):
```powershell
$env:DB_URL = "jdbc:postgresql://localhost:5432/dome_planetarium"
$env:DB_USER = "postgres"
$env:DB_PASSWORD = "ваш_пароль_postgresql"
```

---

## 4. Сборка, запуск и тестирование

```bash
# В распакованном архиве:
cd src/java
# (в GitHub-репозитории: cd java/src)

# Сборка проекта
mvn clean compile

# Запуск программы с подключением к PostgreSQL
mvn spring-boot:run

# Запуск всех 12 автотестов с выводом таблицы протокола тестирования
mvn test
```

Перед каждым тестом аннотация `@Sql` автоматически восстанавливает исходные таблицы и данные из `db/schema.sql` и `db/seed.sql`. Для ручной проверки таблиц в PostgreSQL используйте:
```bash
psql -U postgres -d dome_planetarium -f db/queries.sql
```
