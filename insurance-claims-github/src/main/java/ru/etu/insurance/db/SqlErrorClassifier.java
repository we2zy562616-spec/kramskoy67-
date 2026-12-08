package ru.etu.insurance.db;

import java.sql.SQLException;

/**
 * Преобразует SQLException в {@link ErrorKind} по коду SQLState (стандарт SQL / PostgreSQL).
 *
 * @author Крамской Максим Денисович, группа ИСП-33
 */
public final class SqlErrorClassifier {

    private SqlErrorClassifier() {
    }

    public static ErrorKind classify(SQLException e) {
        String state = findSqlState(e);
        if (state == null) {
            return ErrorKind.UNKNOWN;
        }
        switch (state) {
            case "23505": return ErrorKind.INTEGRITY_DUPLICATE;
            case "23503": return ErrorKind.INTEGRITY_FOREIGN_KEY;
            case "23502": return ErrorKind.INTEGRITY_NOT_NULL;
            case "23514": return ErrorKind.INTEGRITY_CHECK;
            case "22001": return ErrorKind.DATA_TOO_LONG;
            case "42501": return ErrorKind.PERMISSION;
            case "42601":   // syntax_error
            case "42703":   // undefined_column
            case "42P01":   // undefined_table
            case "42883":   // undefined_function
                return ErrorKind.SYNTAX;
            case "57014":                                   // query_canceled (statement timeout)
            case "55P03": return ErrorKind.TIMEOUT;         // lock_not_available (lock timeout)
            case "40001":                                   // serialization_failure
            case "40P01": return ErrorKind.CONCURRENCY;     // deadlock_detected
            default:
                break;
        }
        if (state.startsWith("08") || state.startsWith("57P")) {
            return ErrorKind.CONNECTION;                    // 08xxx связь, 57P01 сервер остановлен
        }
        if (state.startsWith("53")) {
            return ErrorKind.CONNECTION;                    // 53300 слишком много соединений
        }
        return ErrorKind.UNKNOWN;
    }

    /** Ищет SQLState в самой ошибке и в цепочке вложенных причин. */
    static String findSqlState(Throwable t) {
        int depth = 0;
        while (t != null && depth++ < 10) {
            if (t instanceof SQLException) {
                String s = ((SQLException) t).getSQLState();
                if (s != null) {
                    return s;
                }
            }
            t = t.getCause();
        }
        return null;
    }
}
