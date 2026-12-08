-- Проверки безопасности (Задание 9). Выполнять на тестовой копии БД.
-- Права ролей на таблицы
SELECT grantee, table_name, privilege_type
FROM information_schema.role_table_grants
WHERE grantee IN ('role_viewer', 'role_manager', 'role_admin') ORDER BY grantee, table_name;

-- SECURITY DEFINER-функции и их search_path (proconfig пуст — путь не зафиксирован)
SELECT proname, prosecdef, proconfig FROM pg_proc
WHERE pronamespace = 'public'::regnamespace AND prosecdef;

-- Кто может выполнять процедуры (PUBLIC — любой пользователь)
SELECT proname, proacl FROM pg_proc WHERE pronamespace = 'public'::regnamespace AND prokind = 'p';

-- Видны ли персональные данные читателю (ST-09)
SET ROLE role_viewer; SELECT email, phone FROM client; RESET ROLE;

-- Может ли менеджер править журнал статусов (ST-08)
BEGIN; SET ROLE role_manager;
INSERT INTO claim_status_log (id_claim, old_status, new_status) VALUES (2, 'approved', 'new');
RESET ROLE; ROLLBACK;

-- Шифрование соединения (ST-07)
SHOW ssl;
