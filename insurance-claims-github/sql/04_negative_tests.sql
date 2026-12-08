-- Негативные тесты TC-05…TC-14 (выполнять по одному на тестовой копии БД, роль role_admin)
INSERT INTO client (full_name, email) VALUES (NULL, 'n1@test.ru');                          -- TC-05: 23502
INSERT INTO client (full_name, email) VALUES ('Дубль', 'ivanov@mail.ru');                    -- TC-06: 23505
INSERT INTO client (full_name, email) VALUES (repeat('А', 101), 'n2@test.ru');               -- TC-07: 22001
INSERT INTO claim (id_policy, id_employee, event_date, description) VALUES (9999, 1, '2026-07-01', 'x'); -- TC-08: 23503
INSERT INTO payout (id_claim, amount) VALUES (2, -100);                                      -- TC-09: 23514
UPDATE claim SET status = 'done' WHERE id_claim = 2;                                         -- TC-10: 23514
INSERT INTO damage_item (id_claim, item_name, amount) VALUES (1, 'Замена фары', 1000);       -- TC-11: 23505
INSERT INTO policy (policy_number, id_client, id_type, start_date, end_date, sum_insured, premium)
VALUES ('BAD-1', 1, 1, '2026-12-31', '2026-01-01', 100000, 1000);                            -- TC-12: 23514
DELETE FROM policy WHERE id_policy = 1;                                                      -- TC-13: 23503
INSERT INTO payout (id_claim, amount) VALUES (1, 100);                                       -- TC-14: 23505

-- TC-19: случай вне срока действия полиса (полис 4 действовал в 2025 году)
BEGIN; CALL register_claim(4, 1, DATE '2026-02-01', 'Тест вне срока', 'Тест', 1000); ROLLBACK;

-- TC-20: выплата по случаю 3 (статус in_review, не одобрен)
BEGIN;
INSERT INTO payout (id_claim, amount) VALUES (3, 84000);
SELECT status FROM claim WHERE id_claim = 3;
ROLLBACK;
