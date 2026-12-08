package ru.etu.insurance.demo;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * УЧЕБНЫЙ ПРИМЕР УЯЗВИМОГО КОДА (Задание 9). НЕ использовать в приложении!
 * Запрос собирается конкатенацией строк, поэтому возможна SQL-инъекция.
 * Исправленный вариант — ClaimDao.findClientByEmail (PreparedStatement).
 * Запускать только на тестовой копии БД.
 *
 * @author Крамской Максим Денисович, группа ИСП-33
 */
public final class VulnerableClientDao {

    public List<String> findByEmail(Connection con, String email) throws SQLException {
        String sql = "SELECT id_client, full_name, email FROM client WHERE email = '" + email + "'";  // УЯЗВИМО
        List<String> result = new ArrayList<>();
        try (Statement st = con.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                result.add(rs.getInt(1) + " | " + rs.getString(2) + " | " + rs.getString(3));
            }
        }
        return result;
    }
}
