package ru.etu.insurance.db;

import ru.etu.insurance.db.Models.ClaimInfo;
import ru.etu.insurance.db.Models.ClaimResult;
import ru.etu.insurance.db.Models.ClientInfo;
import ru.etu.insurance.db.Models.PayoutByType;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Модуль доступа к БД «Учёт страховых случаев» (PostgreSQL).
 * Все запросы параметризованные (PreparedStatement) — защита от SQL-инъекций.
 *
 * @author Крамской Максим Денисович, группа ИСП-33
 */
public final class ClaimDao {

    private final RetryExecutor executor;

    public ClaimDao(RetryExecutor executor) {
        this.executor = executor;
    }

    /** Незавершённые страховые случаи (не выплачены и не отклонены) с полисом и клиентом. */
    public List<ClaimInfo> findOpenClaims() {
        final String sql = """
                SELECT c.id_claim, p.policy_number, cl.full_name AS client, t.name AS insurance_type,
                       c.event_date, COALESCE(SUM(di.amount), 0) AS claimed_amount, c.status
                FROM claim c
                JOIN policy p          ON p.id_policy = c.id_policy
                JOIN client cl         ON cl.id_client = p.id_client
                JOIN insurance_type t  ON t.id_type = p.id_type
                LEFT JOIN damage_item di ON di.id_claim = c.id_claim
                WHERE c.status NOT IN ('paid', 'rejected')
                GROUP BY c.id_claim, p.policy_number, cl.full_name, t.name, c.event_date, c.status
                ORDER BY c.event_date, c.id_claim
                """;
        return executor.execute(con -> {
            try (PreparedStatement ps = con.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
                return readClaims(rs);
            }
        });
    }

    /** Добавляет клиента и возвращает его id. Повторный e-mail → ErrorKind.INTEGRITY_DUPLICATE. */
    public int addClient(String fullName, String email, String phone) {
        final String sql = "INSERT INTO client (full_name, email, phone) VALUES (?, ?, ?) RETURNING id_client";
        return executor.execute(con -> {
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setString(1, fullName);
                ps.setString(2, email);
                ps.setString(3, phone);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    return rs.getInt(1);
                }
            }
        });
    }

    public Optional<ClientInfo> findClientByEmail(String email) {
        final String sql = "SELECT id_client, full_name, email, phone FROM client WHERE email = ?";
        return executor.execute(con -> {
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setString(1, email);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return Optional.of(new ClientInfo(rs.getInt(1), rs.getString(2),
                                rs.getString(3), rs.getString(4)));
                    }
                    return Optional.<ClientInfo>empty();
                }
            }
        });
    }

    /**
     * Регистрация страхового случая одной транзакцией: claim + damage_item.
     * Если что-то пошло не так — откат, в БД не остаётся «случая без описания ущерба».
     */
    public ClaimResult registerClaim(int policyId, int employeeId, LocalDate eventDate,
                                     String description, String itemName, BigDecimal amount) {
        return executor.execute(con -> {
            boolean oldAutoCommit = con.getAutoCommit();
            con.setAutoCommit(false);
            try {
                if (!policyCoversDate(con, policyId, eventDate)) {
                    throw new DataAccessException(ErrorKind.BUSINESS_RULE,
                            "Полис " + policyId + " не действовал на дату " + eventDate);
                }
                int claimId;
                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO claim (id_policy, id_employee, event_date, description, status) "
                                + "VALUES (?, ?, ?, ?, 'new') RETURNING id_claim")) {
                    ps.setInt(1, policyId);
                    ps.setInt(2, employeeId);
                    ps.setObject(3, eventDate);
                    ps.setString(4, description);
                    try (ResultSet rs = ps.executeQuery()) {
                        rs.next();
                        claimId = rs.getInt(1);
                    }
                }
                int itemId;
                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO damage_item (id_claim, item_name, amount) VALUES (?, ?, ?) RETURNING id_item")) {
                    ps.setInt(1, claimId);
                    ps.setString(2, itemName);
                    ps.setBigDecimal(3, amount);
                    try (ResultSet rs = ps.executeQuery()) {
                        rs.next();
                        itemId = rs.getInt(1);
                    }
                }
                con.commit();
                return new ClaimResult(claimId, itemId);
            } catch (SQLException | RuntimeException e) {
                con.rollback();
                throw e;
            } finally {
                con.setAutoCommit(oldAutoCommit);
            }
        });
    }

    private boolean policyCoversDate(Connection con, int policyId, LocalDate eventDate) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(
                "SELECT 1 FROM policy WHERE id_policy = ? AND ? BETWEEN start_date AND end_date")) {
            ps.setInt(1, policyId);
            ps.setObject(2, eventDate);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /** Выплата по случаю. Триггер trg_payout_after_insert сам переводит случай в статус paid. */
    public void payClaim(int claimId, BigDecimal amount) {
        final String sql = "INSERT INTO payout (id_claim, amount) VALUES (?, ?)";
        executor.execute(con -> {
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setInt(1, claimId);
                ps.setBigDecimal(2, amount);
                ps.executeUpdate();
                return null;
            }
        });
    }

    /** Отклонение случая, по которому выплата ещё не произведена. Возвращает true, если случай отклонён. */
    public boolean rejectClaim(int claimId) {
        final String sql = "UPDATE claim SET status = 'rejected' "
                + "WHERE id_claim = ? AND status IN ('new', 'in_review')";
        return executor.execute(con -> {
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setInt(1, claimId);
                return ps.executeUpdate() == 1;
            }
        });
    }

    /** Страховые случаи клиента с суммой заявленного ущерба и статусом. */
    public List<ClaimInfo> findClaimsByClient(int clientId) {
        final String sql = """
                SELECT c.id_claim, p.policy_number, cl.full_name AS client, t.name AS insurance_type,
                       c.event_date, COALESCE(SUM(di.amount), 0) AS claimed_amount, c.status
                FROM policy p
                JOIN client cl         ON cl.id_client = p.id_client
                JOIN insurance_type t  ON t.id_type = p.id_type
                JOIN claim c           ON c.id_policy = p.id_policy
                LEFT JOIN damage_item di ON di.id_claim = c.id_claim
                WHERE p.id_client = ?
                GROUP BY c.id_claim, p.policy_number, cl.full_name, t.name, c.event_date, c.status
                ORDER BY c.event_date, c.id_claim
                """;
        return executor.execute(con -> {
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setInt(1, clientId);
                try (ResultSet rs = ps.executeQuery()) {
                    return readClaims(rs);
                }
            }
        });
    }

    /** «Тяжёлый» отчёт: JOIN + GROUP BY — число случаев и сумма выплат по каждому виду страхования. */
    public List<PayoutByType> payoutsByType() {
        final String sql = """
                SELECT t.id_type, t.name,
                       COALESCE(s.claims_count, 0) AS claims_count,
                       COALESCE(s.paid_count, 0)   AS paid_count,
                       COALESCE(s.paid_total, 0)   AS paid_total
                FROM insurance_type t
                LEFT JOIN (
                    SELECT p.id_type,
                           COUNT(*)                          AS claims_count,
                           COUNT(po.id_payout)               AS paid_count,
                           COALESCE(SUM(po.amount), 0)       AS paid_total
                    FROM claim c
                    JOIN policy p        ON p.id_policy = c.id_policy
                    LEFT JOIN payout po  ON po.id_claim = c.id_claim
                    GROUP BY p.id_type
                ) s ON s.id_type = t.id_type
                ORDER BY paid_total DESC, t.name
                """;
        return executor.execute(con -> {
            try (PreparedStatement ps = con.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
                List<PayoutByType> list = new ArrayList<>();
                while (rs.next()) {
                    list.add(new PayoutByType(rs.getInt(1), rs.getString(2), rs.getLong(3),
                            rs.getLong(4), rs.getBigDecimal(5)));
                }
                return list;
            }
        });
    }

    private static List<ClaimInfo> readClaims(ResultSet rs) throws SQLException {
        List<ClaimInfo> list = new ArrayList<>();
        while (rs.next()) {
            list.add(new ClaimInfo(rs.getInt(1), rs.getString(2), rs.getString(3), rs.getString(4),
                    rs.getObject(5, LocalDate.class), rs.getBigDecimal(6), rs.getString(7)));
        }
        return list;
    }
}
