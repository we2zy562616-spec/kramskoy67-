package ru.etu.insurance.db;

/**
 * Тип ошибки при работе с БД. Определяется по коду SQLState, который возвращает PostgreSQL.
 *
 * @author Крамской Максим Денисович, группа ИСП-33
 */
public enum ErrorKind {
    SYNTAX("Ошибка в SQL-запросе (синтаксис, нет таблицы или столбца)", false),
    INTEGRITY_DUPLICATE("Запись с такими данными уже существует (нарушение UNIQUE)", false),
    INTEGRITY_FOREIGN_KEY("Связанная запись не найдена или на неё есть ссылки (нарушение FOREIGN KEY)", false),
    INTEGRITY_NOT_NULL("Не заполнено обязательное поле (нарушение NOT NULL)", false),
    INTEGRITY_CHECK("Значение не проходит проверку CHECK", false),
    DATA_TOO_LONG("Значение длиннее допустимого размера поля", false),
    PERMISSION("Недостаточно прав для выполнения операции", false),
    CONNECTION("Нет связи с сервером БД", true),
    CONCURRENCY("Конфликт одновременного доступа (взаимоблокировка / сериализация)", true),
    TIMEOUT("Превышено время ожидания ответа БД", false),
    BUSINESS_RULE("Нарушено бизнес-правило приложения", false),
    UNKNOWN("Неизвестная ошибка БД", false);

    private final String message;
    private final boolean transientError;

    ErrorKind(String message, boolean transientError) {
        this.message = message;
        this.transientError = transientError;
    }

    /** Сообщение, понятное пользователю. */
    public String message() {
        return message;
    }

    /** Временная ошибка: имеет смысл повторить операцию. */
    public boolean isTransient() {
        return transientError;
    }
}
