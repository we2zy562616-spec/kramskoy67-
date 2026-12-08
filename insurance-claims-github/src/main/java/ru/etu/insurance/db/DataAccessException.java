package ru.etu.insurance.db;

import java.sql.SQLException;

/**
 * Единое исключение модуля доступа к БД. Скрывает от верхних слоёв детали JDBC.
 *
 * @author Крамской Максим Денисович, группа ИСП-33
 */
public class DataAccessException extends RuntimeException {

    private final ErrorKind kind;
    private final String sqlState;

    public DataAccessException(ErrorKind kind, SQLException cause) {
        super(kind.message(), cause);
        this.kind = kind;
        this.sqlState = cause == null ? null : cause.getSQLState();
    }

    public DataAccessException(ErrorKind kind, String message) {
        super(message);
        this.kind = kind;
        this.sqlState = null;
    }

    public ErrorKind getKind() {
        return kind;
    }

    public String getSqlState() {
        return sqlState;
    }
}
