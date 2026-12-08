package ru.etu.insurance.db;

import java.sql.Connection;
import java.sql.SQLException;

/** Операция над БД, выполняемая на переданном соединении. */
@FunctionalInterface
public interface SqlAction<T> {
    T run(Connection connection) throws SQLException;
}
