package ru.etu.insurance.db;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Выполняет операцию с БД и повторяет её при ВРЕМЕННЫХ ошибках (потеря связи, взаимоблокировка).
 * Ошибки целостности и синтаксиса не повторяются — повтор их не исправит.
 *
 * @author Крамской Максим Денисович, группа ИСП-33
 */
public final class RetryExecutor {

    private static final Logger LOG = Logger.getLogger(RetryExecutor.class.getName());

    /** Пауза между попытками; в тестах заменяется на «пустую». */
    @FunctionalInterface
    public interface Sleeper {
        void sleep(long millis) throws InterruptedException;
    }

    private final ConnectionProvider provider;
    private final int maxAttempts;
    private final long baseDelayMillis;
    private final Sleeper sleeper;

    public RetryExecutor(ConnectionProvider provider, int maxAttempts, long baseDelayMillis) {
        this(provider, maxAttempts, baseDelayMillis, Thread::sleep);
    }

    public RetryExecutor(ConnectionProvider provider, int maxAttempts, long baseDelayMillis, Sleeper sleeper) {
        this.provider = provider;
        this.maxAttempts = maxAttempts;
        this.baseDelayMillis = baseDelayMillis;
        this.sleeper = sleeper;
    }

    public <T> T execute(SqlAction<T> action) {
        int attempt = 1;
        while (true) {
            try (Connection connection = provider.open()) {
                return action.run(connection);
            } catch (SQLException e) {
                ErrorKind kind = SqlErrorClassifier.classify(e);
                if (kind.isTransient() && attempt < maxAttempts) {
                    long delay = baseDelayMillis << (attempt - 1);      // 1, 2, 4 ... секунды
                    LOG.log(Level.WARNING, "Попытка {0} из {1} не удалась ({2}, SQLState={3}). Повтор через {4} мс",
                            new Object[]{attempt, maxAttempts, kind, e.getSQLState(), delay});
                    pause(delay);
                    attempt++;
                    continue;
                }
                LOG.log(Level.SEVERE, "Операция не выполнена: " + kind + ", SQLState=" + e.getSQLState(), e);
                throw new DataAccessException(kind, e);
            }
        }
    }

    private void pause(long millis) {
        try {
            sleeper.sleep(millis);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            throw new DataAccessException(ErrorKind.UNKNOWN, "Повтор прерван");
        }
    }
}
