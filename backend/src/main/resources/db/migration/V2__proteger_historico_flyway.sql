-- Impede a aplicação de alterar o histórico de migrations. A permissão vem dos
-- privilégios padrão de infra/permissoes.sql, que valem para toda tabela nova.
-- O Flyway não é afetado: ele roda como dono da tabela.
DO $$
BEGIN
    -- Sem o papel (outro ambiente) ou sem a tabela (execução fora do Flyway),
    -- não há o que revogar.
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'cobrai_app')
        AND to_regclass('flyway_schema_history') IS NOT NULL THEN
        REVOKE INSERT, UPDATE, DELETE, TRUNCATE ON flyway_schema_history FROM cobrai_app;
    END IF;
END
$$;
