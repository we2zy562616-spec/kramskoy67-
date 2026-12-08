-- БД «Учёт страховых случаев» (insurance_claims), PostgreSQL 18. Автор: Крамской Максим Денисович, ИСП-33

CREATE TABLE insurance_type (
    id_type     SERIAL PRIMARY KEY,
    name        VARCHAR(60) NOT NULL UNIQUE,
    description VARCHAR(200)
);

CREATE TABLE client (
    id_client SERIAL PRIMARY KEY,
    full_name VARCHAR(100) NOT NULL,
    email     VARCHAR(100) NOT NULL UNIQUE,
    phone     VARCHAR(20)
);

CREATE TABLE employee (
    id_employee SERIAL PRIMARY KEY,
    full_name   VARCHAR(100) NOT NULL,
    job_title   VARCHAR(60)  NOT NULL
);

CREATE TABLE policy (
    id_policy     SERIAL PRIMARY KEY,
    policy_number VARCHAR(20)   NOT NULL UNIQUE,
    id_client     INT NOT NULL REFERENCES client (id_client)         ON DELETE RESTRICT,
    id_type       INT NOT NULL REFERENCES insurance_type (id_type)   ON DELETE RESTRICT,
    start_date    DATE          NOT NULL,
    end_date      DATE          NOT NULL,
    sum_insured   NUMERIC(12,2) NOT NULL CHECK (sum_insured > 0),
    premium       NUMERIC(10,2) NOT NULL CHECK (premium >= 0),
    status        VARCHAR(10)   NOT NULL DEFAULT 'active'
                  CHECK (status IN ('active', 'expired', 'cancelled')),
    CHECK (end_date > start_date)
);

CREATE TABLE claim (
    id_claim      SERIAL PRIMARY KEY,
    id_policy     INT NOT NULL REFERENCES policy (id_policy)     ON DELETE RESTRICT,
    id_employee   INT NOT NULL REFERENCES employee (id_employee) ON DELETE RESTRICT,
    event_date    DATE         NOT NULL,
    registered_at TIMESTAMP    NOT NULL DEFAULT now(),
    description   VARCHAR(500) NOT NULL,
    status        VARCHAR(10)  NOT NULL DEFAULT 'new'
                  CHECK (status IN ('new', 'in_review', 'approved', 'rejected', 'paid'))
);

CREATE TABLE damage_item (
    id_item   SERIAL PRIMARY KEY,
    id_claim  INT NOT NULL REFERENCES claim (id_claim) ON DELETE CASCADE,
    item_name VARCHAR(100)  NOT NULL,
    amount    NUMERIC(12,2) NOT NULL CHECK (amount > 0),
    UNIQUE (id_claim, item_name)
);

CREATE TABLE claim_document (
    id_document SERIAL PRIMARY KEY,
    id_claim    INT NOT NULL REFERENCES claim (id_claim) ON DELETE CASCADE,
    doc_type    VARCHAR(30)  NOT NULL,
    file_name   VARCHAR(100) NOT NULL,
    UNIQUE (id_claim, file_name)
);

CREATE TABLE payout (
    id_payout   SERIAL PRIMARY KEY,
    id_claim    INT NOT NULL UNIQUE REFERENCES claim (id_claim) ON DELETE RESTRICT,
    amount      NUMERIC(12,2) NOT NULL CHECK (amount > 0),
    payout_date DATE NOT NULL DEFAULT current_date
);

CREATE TABLE claim_status_log (
    id_log     SERIAL PRIMARY KEY,
    id_claim   INT NOT NULL REFERENCES claim (id_claim) ON DELETE CASCADE,
    old_status VARCHAR(10),
    new_status VARCHAR(10) NOT NULL,
    changed_at TIMESTAMP NOT NULL DEFAULT now()
);

-- Серверная логика (исходная версия)
CREATE FUNCTION trg_payout_set_paid() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    UPDATE claim SET status = 'paid' WHERE id_claim = NEW.id_claim;
    RETURN NEW;
END;
$$;
CREATE TRIGGER trg_payout_after_insert AFTER INSERT ON payout
    FOR EACH ROW EXECUTE FUNCTION trg_payout_set_paid();

CREATE FUNCTION trg_claim_log() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.status IS DISTINCT FROM OLD.status THEN
        INSERT INTO claim_status_log (id_claim, old_status, new_status)
        VALUES (NEW.id_claim, OLD.status, NEW.status);
    END IF;
    RETURN NEW;
END;
$$;
CREATE TRIGGER trg_claim_status_log AFTER UPDATE OF status ON claim
    FOR EACH ROW EXECUTE FUNCTION trg_claim_log();

CREATE PROCEDURE register_claim(IN p_policy INT, IN p_employee INT, IN p_event DATE,
                                IN p_description TEXT, IN p_item TEXT, IN p_amount NUMERIC)
LANGUAGE plpgsql SECURITY DEFINER AS $$
DECLARE
    v_claim INT;
BEGIN
    INSERT INTO claim (id_policy, id_employee, event_date, description, status)
    VALUES (p_policy, p_employee, p_event, p_description, 'new') RETURNING id_claim INTO v_claim;
    INSERT INTO damage_item (id_claim, item_name, amount) VALUES (v_claim, p_item, p_amount);
    RAISE NOTICE 'Зарегистрирован страховой случай № %', v_claim;
END;
$$;

-- Роли
CREATE ROLE role_viewer;
CREATE ROLE role_manager;
CREATE ROLE role_admin;
GRANT SELECT ON ALL TABLES IN SCHEMA public TO role_viewer, role_manager;
GRANT INSERT, UPDATE ON client, claim, damage_item, claim_document, payout TO role_manager;
GRANT INSERT ON claim_status_log TO role_manager;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO role_manager;
GRANT ALL PRIVILEGES ON ALL TABLES IN SCHEMA public TO role_admin;
GRANT ALL PRIVILEGES ON ALL SEQUENCES IN SCHEMA public TO role_admin;

-- Начальные данные
INSERT INTO insurance_type (name, description) VALUES
 ('ОСАГО', 'Обязательное страхование гражданской ответственности владельцев ТС'),
 ('КАСКО', 'Добровольное страхование транспортного средства'),
 ('ДМС', 'Добровольное медицинское страхование'),
 ('Страхование имущества', 'Квартира, дом, домашнее имущество');
INSERT INTO client (full_name, email, phone) VALUES
 ('Иванов Пётр Сергеевич', 'ivanov@mail.ru', '+79001112233'),
 ('Смирнова Анна Олеговна', 'smirnova@mail.ru', '+79004445566'),
 ('Кузнецов Денис Андреевич', 'kuznetsov@mail.ru', NULL);
INSERT INTO employee (full_name, job_title) VALUES
 ('Орлова Мария Ивановна', 'Страховой агент'),
 ('Беляев Игорь Павлович', 'Эксперт-оценщик');
INSERT INTO policy (policy_number, id_client, id_type, start_date, end_date, sum_insured, premium, status) VALUES
 ('ОСАГО-0001', 1, 1, '2026-01-10', '2027-01-09',  500000,  8500, 'active'),
 ('КАСКО-0002', 1, 2, '2026-02-01', '2027-01-31', 1200000, 65000, 'active'),
 ('ИМ-0003',    2, 4, '2026-03-15', '2027-03-14', 2000000, 14000, 'active'),
 ('ДМС-0004',   3, 3, '2025-01-01', '2025-12-31',  300000, 22000, 'expired');
INSERT INTO claim (id_policy, id_employee, event_date, description, status) VALUES
 (1, 1, '2026-04-12', 'ДТП: столкновение на перекрёстке', 'paid'),
 (2, 1, '2026-05-20', 'Повреждение кузова при парковке', 'approved'),
 (3, 2, '2026-06-03', 'Залив квартиры из-за прорыва трубы', 'in_review');
INSERT INTO damage_item (id_claim, item_name, amount) VALUES
 (1, 'Ремонт переднего бампера', 35000),
 (1, 'Замена фары', 18000),
 (2, 'Покраска двери', 27000),
 (3, 'Ремонт потолка и стен', 84000);
INSERT INTO claim_document (id_claim, doc_type, file_name) VALUES
 (1, 'Справка о ДТП', 'dtp_1.pdf'),
 (2, 'Фото повреждений', 'photo_2.jpg'),
 (3, 'Акт управляющей компании', 'act_3.pdf');
INSERT INTO payout (id_claim, amount, payout_date) VALUES (1, 53000, '2026-05-02');
