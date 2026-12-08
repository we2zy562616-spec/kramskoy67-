-- Q1: выплаты по видам страхования (JOIN 4 таблиц + GROUP BY)
EXPLAIN (ANALYZE, BUFFERS)
SELECT t.name, COUNT(c.id_claim) AS claims, COALESCE(SUM(po.amount), 0) AS paid_total
FROM insurance_type t
JOIN policy p        ON p.id_type = t.id_type
JOIN claim c         ON c.id_policy = p.id_policy
LEFT JOIN payout po  ON po.id_claim = c.id_claim
GROUP BY t.name ORDER BY paid_total DESC;

-- Q2: топ-10 клиентов по сумме выплат
EXPLAIN (ANALYZE, BUFFERS)
SELECT cl.id_client, cl.full_name, SUM(po.amount) AS paid_total
FROM client cl
JOIN policy p ON p.id_client = cl.id_client
JOIN claim c  ON c.id_policy = p.id_policy
JOIN payout po ON po.id_claim = c.id_claim
GROUP BY cl.id_client, cl.full_name ORDER BY paid_total DESC LIMIT 10;

-- Q3: число случаев по видам страхования и статусам
EXPLAIN (ANALYZE, BUFFERS)
SELECT t.name, c.status, COUNT(*)
FROM claim c JOIN policy p ON p.id_policy = c.id_policy
JOIN insurance_type t ON t.id_type = p.id_type
GROUP BY t.name, c.status ORDER BY t.name, c.status;

-- Q4: страховые случаи одного клиента
EXPLAIN (ANALYZE, BUFFERS)
SELECT c.id_claim, c.status, c.event_date, p.policy_number
FROM policy p JOIN claim c ON c.id_policy = p.id_policy
WHERE p.id_client = 777;
