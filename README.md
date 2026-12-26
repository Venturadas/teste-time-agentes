# Cobraí

Ajuda autônomos a saber quem deve, quanto e desde quando, e a cobrar pelo WhatsApp com um clique.

**Situação:** em desenvolvimento, roda só no seu computador. Nada foi publicado.

**Stack:** Java 21, Spring Boot, PostgreSQL 16, Flyway e front em HTML, CSS e JavaScript puros. O front vai dentro do JAR: é um só processo, em um só endereço.

## Configurar (uma vez)

Na raiz do projeto, copie o modelo e preencha as três senhas do `.env`:

```bash
cp .env.example .env
openssl rand -hex 24   # rode três vezes, uma para cada senha
```

Use só letras e números nas senhas: símbolos como `$` podem ser interpretados pelo terminal ou pelo Compose.

| Variável | Para que serve |
|---|---|
| `DB_URL` | endereço do banco, no formato `jdbc:postgresql://` |
| `DB_USER`, `DB_PASSWORD` | acesso da aplicação: só lê e grava dados |
| `DB_MIGRATION_USER`, `DB_MIGRATION_PASSWORD` | dono das tabelas, usado só pelo Flyway |
| `PORT` | porta da aplicação (8080) |
| `COOKIE_SECURE` | `true` com HTTPS; `false` só no computador local |
| `FORWARD_HEADERS_STRATEGY` | `none`; `native` só atrás de um proxy ([publicação](docs/time/deploy.md)) |
| `POSTGRES_PASSWORD` | administrador do banco, só no Docker Compose |

## Rodar com Docker

```bash
docker compose up --build --wait
```

Abra <http://localhost:8080>. O Compose define sozinho `DB_URL` e `COOKIE_SECURE=false`.

- Ver logs: `docker compose logs -f app`
- Parar, mantendo os dados: `docker compose down`
- As senhas do banco são gravadas na primeira subida. Mudar o `.env` depois não as altera.

## Rodar sem Docker

Precisa de Java 21, Maven e PostgreSQL 16 no Ubuntu ou Debian. No `.env`, mude `COOKIE_SECURE` para `false`.

```bash
sudo infra/preparar-banco.sh      # inicia o PostgreSQL e cria papéis e bancos
set -a; source .env; set +a       # carrega as variáveis neste terminal
SERVER_ADDRESS=127.0.0.1 mvn -f backend/pom.xml spring-boot:run
```

Abra <http://localhost:8080>. `SERVER_ADDRESS=127.0.0.1` faz a aplicação atender só este computador: sem ele, qualquer pessoa na mesma rede a acessa, em http.

## Testar

Com o banco preparado e as variáveis carregadas, como acima:

```bash
mvn -f backend/pom.xml clean test     # só unidade, sem banco
mvn -f backend/pom.xml clean verify   # tudo, com PostgreSQL
```

Os testes de integração usam `cobrai_teste`, nunca o banco de `DB_URL`. Para usar outro, defina `TEST_DB_URL`.

## Documentação

- [Escopo](docs/time/escopo.md)
- [Contrato da API](docs/time/contrato-api.md)
- [Banco, backup e restauração](docs/time/banco.md)
- [Publicação e retorno](docs/time/deploy.md)
