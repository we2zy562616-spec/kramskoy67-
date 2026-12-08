package ru.etu.insurance.db;

/**
 * Параметры подключения. Логин и пароль НЕ хранятся в коде — берутся из переменных окружения.
 *
 * @author Крамской Максим Денисович, группа ИСП-33
 */
public final class DbConfig {

    private final String url;
    private final String user;
    private final String password;

    public DbConfig(String url, String user, String password) {
        this.url = url;
        this.user = user;
        this.password = password;
    }

    /** INSURANCE_DB_URL (необязательно), INSURANCE_DB_USER и INSURANCE_DB_PASSWORD (обязательно). */
    public static DbConfig fromEnv() {
        String url = System.getenv().getOrDefault("INSURANCE_DB_URL",
                "jdbc:postgresql://localhost:5432/insurance_claims");
        return new DbConfig(url, required("INSURANCE_DB_USER"), required("INSURANCE_DB_PASSWORD"));
    }

    private static String required(String name) {
        String v = System.getenv(name);
        if (v == null || v.isBlank()) {
            throw new IllegalStateException("Не задана переменная окружения " + name);
        }
        return v;
    }

    public String url() {
        return url;
    }

    public String user() {
        return user;
    }

    public String password() {
        return password;
    }
}
