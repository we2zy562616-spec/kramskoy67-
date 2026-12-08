# Учёт страховых случаев

Консольное приложение для работы с базой данных страховых случаев на **Java 17** и **PostgreSQL**.

## Возможности

- просмотр незавершённых страховых случаев;
- добавление клиентов;
- регистрация страхового случая и позиции ущерба в одной транзакции;
- оформление выплаты;
- просмотр страховых случаев клиента;
- статистика выплат по видам страхования;
- отклонение страхового случая;
- классификация ошибок PostgreSQL и повторные попытки при временных сбоях.

## Технологии

- Java 17
- PostgreSQL
- JDBC (`PreparedStatement` для параметризованных запросов)
- Maven

## Структура проекта

```text
insurance-claims/
├── src/
│   ├── main/java/ru/etu/insurance/
│   │   ├── Main.java
│   │   └── db/
│   └── test/java/ru/etu/insurance/db/
│       └── SelfTest.java
├── sql/
│   ├── 00_schema.sql
│   ├── 01_indexes.sql
│   ├── 02_load_test_data.sql
│   ├── 03_explain.sql
│   ├── 04_negative_tests.sql
│   ├── 05_security_checks.sql
│   └── 06_fixes.sql
├── security-demo/
│   └── VulnerableClientDao.java
├── .env.example
├── .gitignore
└── pom.xml
```

## Требования

- JDK 17 или новее;
- Maven 3.8+;
- PostgreSQL (версия, совместимая с SQL-скриптами проекта).

## Настройка базы данных

1. Создайте базу данных `insurance_claims` в PostgreSQL.
2. Выполните SQL-скрипты из каталога `sql` в нужном порядке. Начните с `00_schema.sql`, затем применяйте остальные скрипты с учётом их назначения и комментариев внутри файлов.
3. Убедитесь, что пользователь приложения имеет необходимые права на таблицы и последовательности.

> Важно: `00_schema.sql` содержит команды создания ролей и выдачи прав. Для первоначальной настройки может потребоваться подключение администратором PostgreSQL. Не запускайте демонстрационные негативные тесты на рабочей базе.

## Настройка подключения

Приложение читает параметры подключения из переменных окружения:

| Переменная | Назначение | Значение по умолчанию |
|---|---|---|
| `INSURANCE_DB_URL` | JDBC URL базы данных | `jdbc:postgresql://localhost:5432/insurance_claims` |
| `INSURANCE_DB_USER` | Пользователь PostgreSQL | нет |
| `INSURANCE_DB_PASSWORD` | Пароль PostgreSQL | нет |

`INSURANCE_DB_USER` и `INSURANCE_DB_PASSWORD` обязательны.

Пример для Linux/macOS:

```bash
export INSURANCE_DB_URL="jdbc:postgresql://localhost:5432/insurance_claims"
export INSURANCE_DB_USER="postgres"
export INSURANCE_DB_PASSWORD="your_password"
```

Пример для Windows PowerShell:

```powershell
$env:INSURANCE_DB_URL = "jdbc:postgresql://localhost:5432/insurance_claims"
$env:INSURANCE_DB_USER = "postgres"
$env:INSURANCE_DB_PASSWORD = "your_password"
```

Файл `.env.example` — только шаблон: Java-приложение само по себе не загружает `.env`. Не публикуйте реальные пароли и другие секреты.

## Сборка и запуск

Из корневой папки проекта:

```bash
mvn clean package
mvn exec:java -Dexec.mainClass=ru.etu.insurance.Main
```

В PowerShell команды те же. Перед запуском должны быть заданы переменные окружения, а PostgreSQL должен быть запущен и доступен.

## Запуск встроенных тестов

Тесты `SelfTest` не требуют реального подключения к PostgreSQL: они проверяют классификацию SQL-ошибок и логику повторных попыток на тестовой заглушке.

```bash
mvn test-compile
mvn exec:java -Dexec.mainClass=ru.etu.insurance.db.SelfTest -Dexec.classpathScope=test
```

## Демонстрация SQL-инъекции

В `security-demo/VulnerableClientDao.java` находится демонстрационный пример уязвимого подхода. Используйте его только для изучения и не применяйте в рабочем приложении. Основной код доступа к данным использует параметризованные запросы.

## Публикация на GitHub

1. Создайте на GitHub новый **Public** или **Private** репозиторий.
2. Не добавляйте при создании README, `.gitignore` или лицензию — они уже подготовлены в этой папке.
3. Распакуйте архив проекта на компьютере.
4. Откройте созданную папку `insurance-claims-github` и загрузите **содержимое папки** в репозиторий (не сам ZIP-файл).
5. Нажмите **Commit changes**.

После загрузки в корне репозитория должны отображаться `src`, `sql`, `security-demo`, `pom.xml`, `README.md` и `.gitignore`.

---

**Примечание:** проект подготовлен к публикации; корректность сборки и запуска зависит от установленной Java, Maven, доступности PostgreSQL и настроек базы данных.
