-- Индексы по внешним ключам (PostgreSQL создаёт их автоматически только для PRIMARY KEY и UNIQUE)
CREATE INDEX idx_policy_id_client  ON policy (id_client);
CREATE INDEX idx_policy_id_type    ON policy (id_type);
CREATE INDEX idx_claim_id_policy   ON claim (id_policy);
CREATE INDEX idx_claim_id_employee ON claim (id_employee);
CREATE INDEX idx_claim_status      ON claim (status);
CREATE INDEX idx_log_id_claim      ON claim_status_log (id_claim);
