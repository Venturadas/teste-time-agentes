# Banco: Cobraí

Dono: Tobias. PostgreSQL 16 com Flyway. Migrations em `backend/src/main/resources/db/migration`.

| Migration | O que faz |
|---|---|
| `V1__criar_tabelas.sql` | tabelas, restrições e índices |
| `V2__proteger_historico_flyway.sql` | impede a aplicação de alterar o histórico de migrations |

Depois da primeira publicação, migration aplicada não se edita: crie outra.

## 1. Diagrama

```mermaid
erDiagram
    usuario ||--o{ cliente : "possui"
    cliente ||--o{ cobranca : "recebe"

    usuario {
        bigint id PK
        varchar nome "até 100"
        varchar email UK "até 254, minúsculas"
        varchar senha_hash "até 100"
    }
    cliente {
        bigint id PK
        bigint usuario_id FK
        varchar nome "até 120"
        varchar telefone "nulo, 8 a 15 dígitos com DDI"
        varchar email "nulo, até 254, minúsculas"
    }
    cobranca {
        bigint id PK
        bigint usuario_id FK "par com cliente_id"
        bigint cliente_id FK "par com usuario_id"
        varchar descricao "até 200"
        numeric valor "12,2: de 0.01 a 9999999.99"
        date vencimento "2000 a 2100"
        date data_pagamento "nulo = em aberto"
    }
```

## 2. Decisões

- **Isolamento entre contas:** `cobranca (usuario_id, cliente_id)` aponta para `cliente (usuario_id, id)`. O banco recusa uma cobrança ligada ao cliente de outra conta. Ele não filtra leituras: toda consulta do back precisa de `usuario_id`.
- **Sem chave direta de `cobranca` para `usuario`:** a chave composta já garante isso por meio do cliente.
- **Sem cascata:** excluir cliente com cobrança falha, mesmo com requisições simultâneas. A conta é apagada na ordem `cobranca`, `cliente`, `usuario`, em uma transação.
- **Sem coluna de situação:** ela muda com a data, então é calculada.
- **Ordem do nome:** `cliente.nome` usa a ordem alfabética do português (`pt-BR-x-icu`). Sem ela, "Álvaro" viria depois de "Zeca". `ORDER BY lower(nome)` já a aplica.
- **Casas decimais:** `numeric(12,2)` arredonda em silêncio o que passar de 2 casas. Recusar é papel do back.
- **Permissões:** `cobrai_app` só lê e grava dados. No histórico do Flyway, só lê.

## 3. Índices

| Índice | Consulta atendida |
|---|---|
| `pk_usuario`, `pk_cliente`, `pk_cobranca` | busca por `id` |
| `uk_usuario_email` | login e e-mail único |
| `uk_cliente_usuario_id (usuario_id, id)` | alvo obrigatório da chave composta |
| `ix_cliente_usuario_nome (usuario_id, lower(nome), id)` | lista de clientes em ordem de nome |
| `ix_cobranca_usuario_pagamento_vencimento (usuario_id, data_pagamento DESC, vencimento, id)` | lista de cobranças, filtros por situação e painel |
| `ix_cobranca_usuario_cliente (usuario_id, cliente_id)` | verificar se o cliente tem cobranças ao excluí-lo; também usado na contagem da lista |

A busca por trecho do nome lê os clientes daquele usuário e filtra. Um índice de trechos (`pg_trgm`) não compensa nesse volume.

**Medição** com `EXPLAIN ANALYZE`: cerca de 200 contas, 8.460 clientes e 100.521 cobranças; a conta testada tem 500 clientes e 5.000 cobranças. Banco local, dados já em memória.

| Consulta | Tempo | Acesso |
|---|---|---|
| Lista de cobranças, primeira página | 0,13 ms | índice, sem ordenar |
| Contagem da lista | 0,41 ms | só índice |
| Atrasadas | 0,47 ms | índice + ordenação de 968 linhas |
| Pagas | 0,04 ms | índice, sem ordenar |
| Próximas 5 | 0,42 ms | índice + ordenação de 1.000 linhas |
| Total a receber e atrasado | 0,43 ms | índice |
| Recebido no mês | 0,12 ms | índice |
| Lista de clientes | 0,05 ms | índice, sem ordenar |
| Busca de cliente por trecho | 0,17 ms | índice + filtro |

Para a lista sair do índice já ordenada, use exatamente:

```sql
ORDER BY data_pagamento DESC NULLS FIRST, vencimento, id
```

Com um `CASE` na ordenação o resultado é igual, mas o banco lê e ordena todas as cobranças da conta (1,2 ms no teste).

## 4. Dados pessoais

| Dado | Por que é guardado | Até quando |
|---|---|---|
| Nome, e-mail e hash da senha do usuário | identificar a conta e permitir o login | exclusão da conta |
| Nome do cliente | saber quem deve | exclusão do cliente ou da conta |
| Telefone do cliente | montar o link do WhatsApp (opcional) | o usuário remover, ou exclusão do cliente ou da conta |
| E-mail do cliente | contato (opcional) | o usuário remover, ou exclusão do cliente ou da conta |
| Descrição, valor e datas da cobrança | saber quanto e desde quando | exclusão da cobrança ou da conta |

- A exclusão é definitiva no banco, mas os dados continuam nos backups até eles vencerem. Sugestão: guardar backups por **14 dias** e informar isso ao usuário.
- Conta abandonada não expira nesta versão: não registramos o último acesso. Definir esse prazo antes de publicar.
- `descricao` é texto livre. A tela não deve incentivar dados sensíveis.

## 5. Backup

Não há backup automático nesta versão. Antes de publicar, agende um diário e guarde uma cópia criptografada fora do servidor.

Execute na raiz do projeto, com `.env` preenchido. O arquivo contém dados pessoais: fica fora do repositório e só o dono o lê (`umask 077`).

```bash
export BANCO=cobrai PASTA="$HOME/backups-cobrai"
(
  set -euo pipefail
  set -a; source .env; set +a
  export PGHOST=localhost PGUSER="$DB_MIGRATION_USER" PGPASSWORD="$DB_MIGRATION_PASSWORD"
  umask 077
  mkdir -p "$PASTA"
  arquivo="$PASTA/$BANCO-$(date +%Y%m%d-%H%M%S).dump"
  pg_dump --format=custom --file="$arquivo" "$BANCO"
  # Lê o índice do arquivo: detecta arquivo ilegível, mas não substitui restaurar.
  pg_restore --list "$arquivo" > /dev/null
  echo "Backup: $arquivo"
)
```

O arquivo não inclui papéis nem senhas. Em um servidor novo, rode antes `infra/preparar-banco.sh`.

## 6. Restauração

Restaure sempre em um banco **novo**. O original fica intacto até a conferência. Execute como root, na raiz do projeto.

**1.** Escolha o arquivo (aqui, o mais recente) e crie o banco vazio:

```bash
export PASTA="$HOME/backups-cobrai" NOVO=cobrai_restaurado
export ARQUIVO="$(ls -t "$PASTA"/*.dump | head -n 1)"
runuser -u postgres -- createdb --owner=cobrai_dono --encoding=UTF8 --template=template0 "$NOVO"
```

**2.** Restaure. Se algo falhar, nada é gravado:

```bash
(
  set -a; source .env; set +a
  PGPASSWORD="$DB_MIGRATION_PASSWORD" pg_restore --host=localhost --username="$DB_MIGRATION_USER" \
    --exit-on-error --single-transaction --dbname="$NOVO" "$ARQUIVO"
)
```

**3.** Aplique as permissões **depois** da restauração. O segundo comando é necessário porque o primeiro devolve à aplicação a escrita no histórico do Flyway:

```bash
runuser -u postgres -- psql -X -q -v ON_ERROR_STOP=1 -d "$NOVO" < infra/permissoes.sql
runuser -u postgres -- psql -X -v ON_ERROR_STOP=1 -d "$NOVO" \
  -c "REVOKE INSERT, UPDATE, DELETE, TRUNCATE ON flyway_schema_history FROM cobrai_app"
```

**4.** Confira. Compare os totais com o banco original, se ele ainda existir. `app_grava` deve ser `f`:

```bash
runuser -u postgres -- psql -X -d "$NOVO" \
  -c "SELECT (SELECT count(*) FROM usuario) AS usuarios, (SELECT count(*) FROM cliente) AS clientes, (SELECT count(*) FROM cobranca) AS cobrancas, (SELECT sum(valor) FROM cobranca) AS total" \
  -c "SELECT version, success, has_table_privilege('cobrai_app', 'flyway_schema_history', 'UPDATE') AS app_grava FROM flyway_schema_history ORDER BY installed_rank"
```

**5.** Pare a aplicação, troque o nome do banco em `DB_URL` no `.env` e inicie de novo. Só apague o banco antigo depois de validar.

Quem excluiu a conta depois do backup volta a existir na restauração: apague essas contas de novo antes de reabrir o sistema.

**Teste feito em 26/12/2026** com um banco descartável de 100.521 cobranças: 1,4 s para backup, restauração e conferência. Contagens, soma dos valores, conteúdo de `cliente` e `cobranca`, estrutura e permissões ficaram iguais; `flyway validate` passou e `cobrai_app` gravou um registro novo. O passo 5 ainda não foi testado com a aplicação.
