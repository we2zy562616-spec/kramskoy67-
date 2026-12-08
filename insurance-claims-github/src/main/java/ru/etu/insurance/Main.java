package ru.etu.insurance;

import ru.etu.insurance.db.ClaimDao;
import ru.etu.insurance.db.DataAccessException;
import ru.etu.insurance.db.DbConfig;
import ru.etu.insurance.db.DriverManagerConnectionProvider;
import ru.etu.insurance.db.Models.ClaimInfo;
import ru.etu.insurance.db.Models.ClaimResult;
import ru.etu.insurance.db.Models.PayoutByType;
import ru.etu.insurance.db.RetryExecutor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Scanner;

/**
 * Консольное приложение «Учёт страховых случаев».
 * Запуск: задать INSURANCE_DB_USER и INSURANCE_DB_PASSWORD, затем java -cp ... ru.etu.insurance.Main
 *
 * @author Крамской Максим Денисович, группа ИСП-33
 */
public final class Main {

    public static void main(String[] args) {
        DbConfig config;
        try {
            config = DbConfig.fromEnv();
        } catch (IllegalStateException e) {
            System.out.println("Ошибка: " + e.getMessage());
            return;
        }
        ClaimDao dao = new ClaimDao(new RetryExecutor(new DriverManagerConnectionProvider(config), 3, 1000));
        Scanner in = new Scanner(System.in);
        while (true) {
            printMenu();
            String choice = in.nextLine().trim();
            if (choice.equals("0")) {
                return;
            }
            try {
                handle(choice, dao, in);
            } catch (DataAccessException e) {
                // Пользователю — понятное сообщение, подробности уже записаны в журнал.
                System.out.println("Ошибка: " + e.getMessage());
            } catch (RuntimeException e) {
                System.out.println("Ошибка ввода: " + e.getMessage());
            }
        }
    }

    private static void handle(String choice, ClaimDao dao, Scanner in) {
        switch (choice) {
            case "1" -> dao.findOpenClaims().forEach(Main::printClaim);
            case "2" -> {
                String name = ask(in, "ФИО: ");
                String email = ask(in, "e-mail: ");
                String phone = ask(in, "Телефон (Enter — пропустить): ");
                int id = dao.addClient(name, email, phone.isBlank() ? null : phone);
                System.out.println("Клиент успешно добавлен, id = " + id);
            }
            case "3" -> {
                int policy = Integer.parseInt(ask(in, "id полиса: "));
                int employee = Integer.parseInt(ask(in, "id сотрудника: "));
                LocalDate date = LocalDate.parse(ask(in, "Дата события (ГГГГ-ММ-ДД): "));
                String descr = ask(in, "Описание события: ");
                String item = ask(in, "Что повреждено: ");
                BigDecimal amount = new BigDecimal(ask(in, "Сумма ущерба: "));
                ClaimResult r = dao.registerClaim(policy, employee, date, descr, item, amount);
                System.out.println("Случай зарегистрирован: № " + r.claimId() + ", позиция ущерба № " + r.itemId());
            }
            case "4" -> {
                int claim = Integer.parseInt(ask(in, "id страхового случая: "));
                BigDecimal amount = new BigDecimal(ask(in, "Сумма выплаты: "));
                dao.payClaim(claim, amount);
                System.out.println("Выплата зарегистрирована, случай переведён в статус paid");
            }
            case "5" -> dao.findClaimsByClient(Integer.parseInt(ask(in, "id клиента: "))).forEach(Main::printClaim);
            case "6" -> {
                for (PayoutByType p : dao.payoutsByType()) {
                    System.out.printf("%-28s случаев: %d, выплачено: %d, сумма: %s%n",
                            p.typeName(), p.claimsCount(), p.paidCount(), p.paidTotal());
                }
            }
            case "7" -> {
                int claim = Integer.parseInt(ask(in, "id страхового случая: "));
                System.out.println(dao.rejectClaim(claim)
                        ? "Случай отклонён" : "Отклонить нельзя: случай не найден или по нему уже есть решение");
            }
            default -> System.out.println("Неизвестный пункт меню");
        }
    }

    private static void printClaim(ClaimInfo c) {
        System.out.printf("№%d | %s | %s | %s | %s | ущерб %s | %s%n", c.idClaim(), c.policyNumber(),
                c.client(), c.insuranceType(), c.eventDate(), c.claimedAmount(), c.status());
    }

    private static String ask(Scanner in, String prompt) {
        System.out.print(prompt);
        return in.nextLine().trim();
    }

    private static void printMenu() {
        System.out.println();
        System.out.println("=== Учёт страховых случаев ===");
        System.out.println("1. Незавершённые страховые случаи");
        System.out.println("2. Добавить клиента");
        System.out.println("3. Зарегистрировать страховой случай");
        System.out.println("4. Оформить выплату");
        System.out.println("5. Страховые случаи клиента");
        System.out.println("6. Выплаты по видам страхования");
        System.out.println("7. Отклонить страховой случай");
        System.out.println("0. Выход");
        System.out.print("Выбор: ");
    }
}
