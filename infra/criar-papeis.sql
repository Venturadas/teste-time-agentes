-- Cria os papéis e os bancos do Cobraí. Pode ser executado várias vezes.
-- As senhas vêm das variáveis de ambiente; nenhuma fica neste arquivo.
-- Execute por infra/preparar-banco.sh, como administrador do PostgreSQL.
\set ON_ERROR_STOP on
\getenv senha_dono DB_MIGRATION_PASSWORD
\getenv senha_app DB_PASSWORD

-- Cria cada papel somente se ainda não existir.
SELECT format('CREATE ROLE %I', papel)
FROM unnest(ARRAY['cobrai_dono', 'cobrai_app']) AS papel
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = papel) \gexec

-- Nenhum dos dois é administrador: um vazamento não compromete o servidor todo.
ALTER ROLE cobrai_dono LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE PASSWORD :'senha_dono';
ALTER ROLE cobrai_app LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE PASSWORD :'senha_app';

SELECT format('CREATE DATABASE %I OWNER cobrai_dono ENCODING ''UTF8'' TEMPLATE template0', banco)
FROM unnest(ARRAY['cobrai', 'cobrai_teste']) AS banco
WHERE NOT EXISTS (SELECT 1 FROM pg_database WHERE datname = banco) \gexec

\connect cobrai
\ir permissoes.sql
\connect cobrai_teste
\ir permissoes.sql
