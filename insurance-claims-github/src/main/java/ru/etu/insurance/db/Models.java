package ru.etu.insurance.db;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Простые неизменяемые объекты для результатов запросов. */
public final class Models {

    private Models() {
    }

    public record ClaimInfo(int idClaim, String policyNumber, String client, String insuranceType,
                            LocalDate eventDate, BigDecimal claimedAmount, String status) {
    }

    public record ClientInfo(int idClient, String fullName, String email, String phone) {
    }

    public record ClaimResult(int claimId, int itemId) {
    }

    public record PayoutByType(int idType, String typeName, long claimsCount, long paidCount,
                               BigDecimal paidTotal) {
    }
}
