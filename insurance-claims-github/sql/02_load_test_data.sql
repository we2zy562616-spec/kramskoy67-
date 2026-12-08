-- Тестовый набор для замеров производительности (только на тестовой копии БД!)
INSERT INTO client (full_name, email, phone)
SELECT 'Клиент ' || g, 'load' || g || '@test.ru', NULL FROM generate_series(1, 20000) g;

INSERT INTO policy (policy_number, id_client, id_type, start_date, end_date, sum_insured, premium, status)
SELECT 'LOAD-' || g,
       (SELECT min(id_client) FROM client WHERE email = 'load1@test.ru') + (g % 20000),
       1 + (g % 4), DATE '2026-01-01', DATE '2026-12-31', 500000, 10000, 'active'
FROM generate_series(1, 40000) g;

INSERT INTO claim (id_policy, id_employee, event_date, description, status)
SELECT (SELECT min(id_policy) FROM policy WHERE policy_number = 'LOAD-1') + (g % 40000),
       1 + (g % 2), DATE '2026-01-01' + (g % 300), 'Тестовый случай ' || g,
       (ARRAY['new', 'in_review', 'approved', 'rejected', 'paid'])[1 + (g % 5)]
FROM generate_series(1, 100000) g;

INSERT INTO damage_item (id_claim, item_name, amount)
SELECT c.id_claim, 'Позиция ущерба', 1000 + (c.id_claim % 50) * 100
FROM claim c WHERE c.description LIKE 'Тестовый случай %';

INSERT INTO payout (id_claim, amount)
SELECT c.id_claim, 1000 + (c.id_claim % 50) * 100
FROM claim c WHERE c.status = 'paid' AND c.description LIKE 'Тестовый случай %';

ANALYZE;
