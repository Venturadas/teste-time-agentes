-- Permissões aplicadas a cada banco. Chamado por criar-papeis.sql.

-- Só os dois papéis do projeto podem conectar.
SELECT format('REVOKE ALL ON DATABASE %I FROM PUBLIC', current_database()) \gexec
SELECT format('GRANT CONNECT ON DATABASE %I TO cobrai_app', current_database()) \gexec

-- O dono cria tabelas; a aplicação apenas usa o que existe no schema.
ALTER SCHEMA public OWNER TO cobrai_dono;
REVOKE ALL ON SCHEMA public FROM PUBLIC;
GRANT USAGE ON SCHEMA public TO cobrai_app;

-- Tabelas que já existirem, caso o script rode depois das migrations.
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO cobrai_app;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO cobrai_app;

-- Tabelas futuras do Flyway já nascem com o acesso certo para a aplicação.
ALTER DEFAULT PRIVILEGES FOR ROLE cobrai_dono IN SCHEMA public
    GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO cobrai_app;
ALTER DEFAULT PRIVILEGES FOR ROLE cobrai_dono IN SCHEMA public
    GRANT USAGE, SELECT ON SEQUENCES TO cobrai_app;

-- O histórico do Flyway é exceção: a aplicação só lê. Fica no fim porque os
-- GRANTs acima devolveriam a escrita. Em banco vazio a tabela não existe e a
-- migration V2 faz o mesmo bloqueio.
SELECT 'REVOKE INSERT, UPDATE, DELETE, TRUNCATE ON public.flyway_schema_history FROM cobrai_app'
WHERE to_regclass('public.flyway_schema_history') IS NOT NULL \gexec
