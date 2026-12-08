package ru.etu.insurance.db;

import java.sql.Connection;
import java.sql.SQLException;

/** Источник соединений с БД (интерфейс позволяет подменять его в тестах). */
public interface ConnectionProvider {
    Connection open() throws SQLException;
}
