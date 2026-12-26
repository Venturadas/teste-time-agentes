#!/usr/bin/env bash
# Inicia o PostgreSQL 16 local (Debian/Ubuntu) e cria papéis e bancos.
# Execute como root, depois de preencher o .env na raiz do projeto.
set -euo pipefail

raiz="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

# Exporta as variáveis para o psql ler as senhas sem expô-las na linha de comando.
set -a
source "$raiz/.env"
set +a
: "${DB_PASSWORD:?Preencha DB_PASSWORD no .env}"
: "${DB_MIGRATION_PASSWORD:?Preencha DB_MIGRATION_PASSWORD no .env}"

if ! pg_ctlcluster 16 main status >/dev/null; then
    pg_ctlcluster 16 main start
fi

# O usuário postgres administra o banco local sem senha, pelo socket.
cd "$raiz/infra"
runuser -u postgres -- psql -X -q -p 5432 -d postgres -f criar-papeis.sql
echo "Banco pronto: cobrai e cobrai_teste em localhost:5432"
