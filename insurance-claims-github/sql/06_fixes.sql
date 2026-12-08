-- Исправления дефектов, найденных при тестировании (Задание 11).
-- Применять ТОЛЬКО на тестовой копии БД, затем повторить регрессионные тесты. Автор: Крамской Максим Денисович, ИСП-33

-- D-01 + D-05: проверка срока действия полиса, фиксированный search_path
CREATE OR REPLACE PROCEDURE public.register_claim(IN p_policy integer, IN p_employee integer, IN p_event date,
                                                  IN p_description text, IN p_item text, IN p_amount numeric)
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public, pg_temp
AS $$
DECLARE
    v_claim INT;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM policy WHERE id_policy = p_policy AND p_event BETWEEN start_date AND end_date) THEN
        RAISE EXCEPTION 'Полис % не действовал на дату %', p_policy, p_event USING ERRCODE = '23514';
    END IF;
    INSERT INTO claim (id_policy, id_employee, event_date, description, status)
    VALUES (p_policy, p_employee, p_event, p_description, 'new') RETURNING id_claim INTO v_claim;
    INSERT INTO damage_item (id_claim, item_name, amount) VALUES (v_claim, p_item, p_amount);
    RAISE NOTICE 'Зарегистрирован страховой случай № %', v_claim;
END;
$$;

-- D-02 + D-03: выплата только по одобренному случаю, на сумму ущерба и не выше страховой суммы полиса
CREATE OR REPLACE FUNCTION public.trg_payout_set_paid() RETURNS trigger
LANGUAGE plpgsql SET search_path = public, pg_temp
AS $$
DECLARE
    v_status text;
    v_due    numeric;
    v_limit  numeric;
BEGIN
    SELECT c.status, p.sum_insured INTO v_status, v_limit
    FROM claim c JOIN policy p ON p.id_policy = c.id_policy
    WHERE c.id_claim = NEW.id_claim FOR UPDATE OF c;
    IF v_status IS DISTINCT FROM 'approved' THEN
        RAISE EXCEPTION 'Выплата возможна только по одобренному случаю (сейчас: %)', v_status;
    END IF;
    SELECT COALESCE(SUM(amount), 0) INTO v_due FROM damage_item WHERE id_claim = NEW.id_claim;
    IF NEW.amount <> v_due THEN
        RAISE EXCEPTION 'Сумма выплаты % не равна сумме ущерба %', NEW.amount, v_due;
    END IF;
    IF NEW.amount > v_limit THEN
        RAISE EXCEPTION 'Сумма выплаты % превышает страховую сумму полиса %', NEW.amount, v_limit;
    END IF;
    UPDATE claim SET status = 'paid' WHERE id_claim = NEW.id_claim;
    RETURN NEW;
END;
$$;

-- D-06: закрыть EXECUTE для PUBLIC, оставить только нужным ролям
REVOKE EXECUTE ON PROCEDURE public.register_claim(integer, integer, date, text, text, numeric) FROM PUBLIC;
GRANT  EXECUTE ON PROCEDURE public.register_claim(integer, integer, date, text, text, numeric) TO role_manager, role_admin;

-- D-08: журнал статусов пишет только триггер (функция SECURITY DEFINER), менеджеру INSERT не нужен
ALTER FUNCTION public.trg_claim_log() SECURITY DEFINER SET search_path = public, pg_temp;
REVOKE INSERT ON claim_status_log FROM role_manager;

-- D-09: читателю — представление без персональных данных
CREATE VIEW public.v_client_public AS
    SELECT id_client, full_name, left(email, 1) || '***' || substr(email, strpos(email, '@')) AS email_masked
    FROM client;
REVOKE SELECT ON client FROM role_viewer;
GRANT  SELECT ON public.v_client_public TO role_viewer;

-- D-04: индексы на внешние ключи — см. 01_indexes.sql
