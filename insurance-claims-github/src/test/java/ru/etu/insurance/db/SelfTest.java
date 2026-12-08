package ru.etu.insurance.db;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Проверка логики классификации ошибок и повторных попыток БЕЗ реальной БД
 * (соединение подменяется заглушкой). Запуск: java -cp out ru.etu.insurance.db.SelfTest
 *
 * @author Крамской Максим Денисович, группа ИСП-33
 */
public final class SelfTest {

    private static int failed = 0;

    public static void main(String[] args) {
        testClassifier();
        testRetrySucceedsAfterTransientErrors();
        testRetryExhausted();
        testNoRetryOnIntegrityError();
        testNoRetryOnSyntaxError();
        System.out.println(failed == 0 ? "ВСЕ ТЕСТЫ ПРОЙДЕНЫ" : "ПРОВАЛЕНО ТЕСТОВ: " + failed);
        System.exit(failed == 0 ? 0 : 1);
    }

    private static void testClassifier() {
        check("23505 -> INTEGRITY_DUPLICATE", ErrorKind.INTEGRITY_DUPLICATE, kind("23505"));
        check("23503 -> INTEGRITY_FOREIGN_KEY", ErrorKind.INTEGRITY_FOREIGN_KEY, kind("23503"));
        check("23502 -> INTEGRITY_NOT_NULL", ErrorKind.INTEGRITY_NOT_NULL, kind("23502"));
        check("23514 -> INTEGRITY_CHECK", ErrorKind.INTEGRITY_CHECK, kind("23514"));
        check("22001 -> DATA_TOO_LONG", ErrorKind.DATA_TOO_LONG, kind("22001"));
        check("42601 -> SYNTAX", ErrorKind.SYNTAX, kind("42601"));
        check("42P01 -> SYNTAX", ErrorKind.SYNTAX, kind("42P01"));
        check("08006 -> CONNECTION", ErrorKind.CONNECTION, kind("08006"));
        check("57P01 -> CONNECTION", ErrorKind.CONNECTION, kind("57P01"));
        check("40P01 -> CONCURRENCY", ErrorKind.CONCURRENCY, kind("40P01"));
        check("57014 -> TIMEOUT", ErrorKind.TIMEOUT, kind("57014"));
        check("55P03 -> TIMEOUT", ErrorKind.TIMEOUT, kind("55P03"));
        check("53300 -> CONNECTION", ErrorKind.CONNECTION, kind("53300"));
        check("null -> UNKNOWN", ErrorKind.UNKNOWN, kind(null));
    }

    private static void testRetrySucceedsAfterTransientErrors() {
        FakeProvider provider = new FakeProvider(2, "08006");   // первые 2 соединения «падают»
        List<Long> pauses = new ArrayList<>();
        RetryExecutor ex = new RetryExecutor(provider, 3, 1000, pauses::add);
        String result = ex.execute(c -> "OK");
        check("retry: результат после 2 сбоев", "OK", result);
        check("retry: число попыток = 3", 3, provider.opened);
        check("retry: паузы 1000 и 2000 мс", List.of(1000L, 2000L), pauses);
    }

    private static void testRetryExhausted() {
        FakeProvider provider = new FakeProvider(99, "08001");
        RetryExecutor ex = new RetryExecutor(provider, 3, 1000, ms -> { });
        try {
            ex.execute(c -> "OK");
            check("retry exhausted: должно быть исключение", true, false);
        } catch (DataAccessException e) {
            check("retry exhausted: вид ошибки", ErrorKind.CONNECTION, e.getKind());
            check("retry exhausted: попыток ровно 3", 3, provider.opened);
        }
    }

    private static void testNoRetryOnIntegrityError() {
        FakeProvider provider = new FakeProvider(0, null);
        RetryExecutor ex = new RetryExecutor(provider, 3, 1000, ms -> { });
        try {
            ex.execute(c -> { throw new SQLException("duplicate key", "23505"); });
            check("integrity: должно быть исключение", true, false);
        } catch (DataAccessException e) {
            check("integrity: вид ошибки", ErrorKind.INTEGRITY_DUPLICATE, e.getKind());
            check("integrity: повторов нет (1 попытка)", 1, provider.opened);
        }
    }

    private static void testNoRetryOnSyntaxError() {
        FakeProvider provider = new FakeProvider(0, null);
        RetryExecutor ex = new RetryExecutor(provider, 3, 1000, ms -> { });
        try {
            ex.execute(c -> { throw new SQLException("syntax error at or near \"SELEC\"", "42601"); });
            check("syntax: должно быть исключение", true, false);
        } catch (DataAccessException e) {
            check("syntax: вид ошибки", ErrorKind.SYNTAX, e.getKind());
            check("syntax: повторов нет (1 попытка)", 1, provider.opened);
        }
    }

    // ---- вспомогательное ----

    private static ErrorKind kind(String state) {
        return SqlErrorClassifier.classify(new SQLException("test", state));
    }

    private static void check(String name, Object expected, Object actual) {
        boolean ok = expected.equals(actual);
        System.out.println((ok ? "PASS  " : "FAIL  ") + name + (ok ? "" : "  (ожидалось " + expected + ", получено " + actual + ")"));
        if (!ok) {
            failed++;
        }
    }

    /** Заглушка: первые {@code failures} вызовов open() бросают SQLException с заданным SQLState. */
    private static final class FakeProvider implements ConnectionProvider {
        private final int failures;
        private final String state;
        int opened = 0;

        FakeProvider(int failures, String state) {
            this.failures = failures;
            this.state = state;
        }

        @Override
        public Connection open() throws SQLException {
            opened++;
            if (opened <= failures) {
                throw new SQLException("Connection refused (имитация)", state);
            }
            return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(),
                    new Class<?>[]{Connection.class}, (proxy, method, a) -> {
                        Class<?> r = method.getReturnType();
                        if (r == boolean.class) return false;
                        if (r == int.class) return 0;
                        return null;
                    });
        }
    }
}
