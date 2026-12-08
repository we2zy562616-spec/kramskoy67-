package ru.etu.insurance.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Открывает соединение через JDBC DriverManager с ограничением времени подключения.
 *
 * @author Крамской Максим Денисович, группа ИСП-33
 */
public final class DriverManagerConnectionProvider implements ConnectionProvider {

    private final DbConfig config;

    public DriverManagerConnectionProvider(DbConfig config) {
        this.config = config;
    }

    @Override
    public Connection open() throws SQLException {
        Properties props = new Properties();
        props.setProperty("user", config.user());
        props.setProperty("password", config.password());
        props.setProperty("connectTimeout", "5");   // секунд на установку соединения
        props.setProperty("socketTimeout", "30");   // секунд ожидания ответа сервера
        props.setProperty("ApplicationName", "insurance-claims");
        return DriverManager.getConnection(config.url(), props);
    }
}
