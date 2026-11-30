-- Roles que usa el código (Roles.java, LoginUserType, @PreAuthorize) y que ninguna migración creaba:
-- en una base nueva el registro fallaba con "El tipo de usuario no es válido".
-- Idempotente: en bases donde los roles ya se crearon a mano (p. ej. Supabase) no cambia nada.

INSERT INTO roles (name, external_name, created_at, updated_at)
SELECT seed.name, seed.external_name, now(), now()
FROM (VALUES ('STUDENT', 'ESTUDIANTE'),
             ('TEACHER', 'DOCENTE'),
             ('SUPERVISOR', 'SUPERVISOR')) AS seed (name, external_name)
WHERE NOT EXISTS (SELECT 1
                  FROM roles r
                  WHERE upper(r.name) = seed.name
                    AND r.deleted_at IS NULL);

-- Mismo límite por defecto que V16 para los roles sin préstamos ilimitados.
INSERT INTO role_loan_limits (role_id, max_equipments, max_active_loans)
SELECT r.id, 2, 1
FROM roles r
WHERE upper(r.name) IN ('STUDENT', 'TEACHER')
  AND r.deleted_at IS NULL
  AND NOT EXISTS (SELECT 1 FROM role_loan_limits l WHERE l.role_id = r.id);
