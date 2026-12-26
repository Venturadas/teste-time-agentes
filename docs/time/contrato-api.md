# Contrato da API: Cobraí

Dono: Alfred. Base: `/api/v1`, na mesma origem do front (sem CORS). Mudança aqui vem antes da mudança no código.

## 1. Rotas

| Método e rota | Permissão | Sucesso | Erros específicos |
|---|---|---|---|
| `GET /csrf` | pública | 204 | |
| `POST /contas` | pública | 201 Conta, já logada | 400, 409, 429 |
| `GET /contas/eu` | logado | 200 Conta | |
| `POST /contas/eu/exclusao` | logado | 204 | 400, 429 |
| `POST /sessoes` (login) | pública | 200 Conta | 400, 401, 429 |
| `DELETE /sessoes/atual` (logout) | pública | 204, mesmo sem sessão | |
| `GET /clientes` | logado | 200 Página de Cliente | 400 |
| `POST /clientes` | logado | 201 Cliente | 400, 409, 429 |
| `GET /clientes/{id}` | dono | 200 Cliente | 404 |
| `PUT /clientes/{id}` | dono | 200 Cliente | 400, 404 |
| `DELETE /clientes/{id}` | dono | 204 | 404, 409 |
| `GET /cobrancas` | logado | 200 Página de Cobrança | 400 |
| `POST /cobrancas` | logado | 201 Cobrança | 400, 409, 429 |
| `GET /cobrancas/{id}` | dono | 200 Cobrança | 404 |
| `PUT /cobrancas/{id}` | dono | 200 Cobrança | 400, 404 |
| `DELETE /cobrancas/{id}` | dono | 204 | 404 |
| `PUT /cobrancas/{id}/pagamento` (marcar paga) | dono | 200 Cobrança | 404 |
| `DELETE /cobrancas/{id}/pagamento` (reabrir) | dono | 200 Cobrança | 404 |
| `GET /painel` | logado | 200 Painel | |

Erros comuns: **401** em toda rota "logado" ou "dono" sem sessão válida; **403** em todo `POST`, `PUT` e `DELETE` sem CSRF válido, inclusive login, cadastro e logout (verificado antes do 401); **400** para `{id}` não numérico ou JSON ilegível; **413** para corpo acima de 16 KB.

Registro de outro usuário responde **404**, igual a um que não existe.

Fora da base: `GET /actuator/health`, pública, 200 com `"status": "UP"`.

Toda resposta traz `X-Request-Id`, o identificador que aparece no log do servidor.

## 2. Convenções

- Corpo em JSON UTF-8 (`Content-Type: application/json`). Campo desconhecido é ignorado.
- `id`: inteiro positivo de 64 bits, gerado pelo banco.
- Dinheiro: número JSON com até 2 casas (`150.00`), nunca texto. Mais de 2 casas é 400; o servidor não arredonda. O front formata em R$.
- Datas: `AAAA-MM-DD`, sem hora. "Hoje" e "mês atual" usam America/Sao_Paulo.
- Textos: espaços das pontas são removidos antes de validar, **exceto em `senha`**. Caracteres de controle são recusados (400).
- Limites de tamanho valem depois dessa limpeza. Obrigatório vazio é 400; opcional vazio vira `null`.
- `PUT` substitui tudo: opcional omitido vira `null`.
- Na resposta, campo sem valor vem como `null`, nunca omitido.

### Paginação

| Parâmetro | Limites | Padrão |
|---|---|---|
| `pagina` | 0 a 100000 (a primeira é 0) | 0 |
| `tamanho` | 1 a 100 | 20 |

Fora do limite é 400. Página além do fim é 200 com `itens` vazio.

```json
{ "itens": [], "pagina": 0, "tamanho": 20, "totalItens": 0, "totalPaginas": 0 }
```

## 3. Sessão e CSRF

**Sessão:** cookie `COBRAI_SESSAO` (HttpOnly, SameSite=Lax, Path=/, Secure em produção). Expira após 2 horas sem uso. O navegador o envia sozinho. Login e cadastro trocam o identificador da sessão.

**CSRF:** todo `POST`, `PUT` e `DELETE` envia no cabeçalho `X-XSRF-TOKEN` o valor do cookie `XSRF-TOKEN`, que é legível por JavaScript.

1. **Primeiro acesso:** o front chama `GET /csrf`. A resposta 204 grava o cookie se ele não existir.
2. **Há sessão?** Em seguida chama `GET /contas/eu`: 200 é logado; 401 é visitante (não é falha).
3. **Depois de cadastro, login, logout ou exclusão da conta:** o token antigo deixa de valer e a própria resposta já grava o novo cookie.
4. **Regra do front:** leia o cookie logo antes de cada escrita e nunca guarde o valor em variável.
5. **403 com `CSRF_INVALIDO`:** chame `GET /csrf` e repita a requisição uma única vez.

**401 com `NAO_AUTENTICADO`** durante o uso: a sessão acabou, volte para a tela de login.

## 4. Erros

Todo erro da API usa `Content-Type: application/problem+json` (ProblemDetail) com estes campos:

```json
{
  "type": "about:blank",
  "title": "Dados inválidos",
  "status": 400,
  "detail": "Confira os campos destacados.",
  "instance": "/api/v1/cobrancas",
  "codigo": "VALIDACAO",
  "erros": {
    "valor": "O valor deve ser maior que zero.",
    "vencimento": "Informe o vencimento."
  }
}
```

- `codigo`: estável; é por ele que o front decide o que fazer.
- `detail`: texto em português que pode ser mostrado ao usuário.
- `erros`: sempre presente. Mapa de nome do campo (ou parâmetro) para **uma** mensagem. É `{}` quando o erro não é de um campo.

| Status | `codigo` | Quando | Chaves em `erros` |
|---|---|---|---|
| 400 | `VALIDACAO` | campo ou parâmetro fora das regras, inclusive `pagina=abc` | os campos inválidos |
| 400 | `REQUISICAO_INVALIDA` | JSON ilegível, tipo errado no corpo (`"valor": "abc"`), data inexistente, `{id}` não numérico ou URL com texto que não é UTF-8 | nenhuma |
| 400 | `SENHA_INCORRETA` | senha errada na exclusão da conta | `senha` |
| 401 | `NAO_AUTENTICADO` | sem sessão, sessão expirada ou conta excluída | nenhuma |
| 401 | `CREDENCIAIS_INVALIDAS` | login: e-mail inexistente ou senha errada, sem dizer qual | nenhuma |
| 403 | `CSRF_INVALIDO` | token CSRF ausente ou inválido | nenhuma |
| 404 | `NAO_ENCONTRADO` | registro inexistente ou de outro usuário; rota inexistente | nenhuma |
| 405 | `METODO_NAO_PERMITIDO` | método não aceito na rota | nenhuma |
| 409 | `EMAIL_JA_CADASTRADO` | cadastro com e-mail em uso | `email` |
| 409 | `CLIENTE_COM_COBRANCAS` | excluir cliente que tem cobrança, paga ou não | nenhuma |
| 409 | `LIMITE_DA_CONTA` | criar além de 2.000 clientes ou 20.000 cobranças; `detail` diz qual | nenhuma |
| 413 | `CORPO_MUITO_GRANDE` | corpo acima de 16 KB | nenhuma |
| 415 | `FORMATO_NAO_SUPORTADO` | corpo que não é JSON | nenhuma |
| 429 | `MUITAS_TENTATIVAS` | limites da seção 5: senha errada, cadastros ou criações | nenhuma |
| 500 | `ERRO_INTERNO` | falha inesperada, sem detalhes técnicos | nenhuma |

## 5. Conta e sessão

| Campo | Tipo | Regra |
|---|---|---|
| `nome` | texto | obrigatório, 1 a 100 |
| `email` | texto | obrigatório, até 254, formato `nome@dominio.com`; gravado em minúsculas e único |
| `senha` | texto | obrigatória, 8 a 72 caracteres e no máximo 72 bytes em UTF-8 (letra com acento ocupa 2). Senhas muito comuns (`12345678`, `senha123`) são recusadas. Nunca volta na resposta |

No login e na exclusão, `senha` só precisa ter de 1 a 72 caracteres: senha curta conta como incorreta.

**`POST /contas`**
```json
{ "nome": "Ana Souza", "email": "ana@exemplo.com", "senha": "uma-senha-boa" }
```
**201** (o mesmo objeto Conta volta em `POST /sessoes` e `GET /contas/eu`)
```json
{ "id": 1, "nome": "Ana Souza", "email": "ana@exemplo.com" }
```

**`POST /sessoes`**
```json
{ "email": "ana@exemplo.com", "senha": "uma-senha-boa" }
```

**`POST /contas/eu/exclusao`**: apaga conta, clientes e cobranças, sem volta, e encerra todas as sessões da conta.
```json
{ "senha": "uma-senha-boa" }
```

**Limite de tentativas:** em 15 minutos contados da primeira falha, no máximo 5 falhas por e-mail + IP e 20 falhas por IP. Ao atingir o limite, as próximas tentativas recebem 429 até o fim dos 15 minutos, mesmo com a senha certa. Vale para e-mail inexistente e inclui as falhas de senha na exclusão da conta. Login correto zera o contador de e-mail + IP. O 429 traz o cabeçalho `Retry-After`, em segundos.

**Limite de cadastros:** em 1 hora contada do primeiro, no máximo 10 cadastros por IP. Conta todo `POST /contas` com dados válidos, inclusive os que respondem 409; erro de validação (400) não conta. Acima disso, 429 no mesmo formato e com `Retry-After`.

**Limites por conta:** até 2.000 clientes e 20.000 cobranças (409 `LIMITE_DA_CONTA`), e até 60 criações por minuto, contadas da primeira e somando clientes e cobranças (429 com `Retry-After`). Conta todo `POST` com campos válidos, mesmo que termine em erro. Editar, pagar e excluir não contam.

**IP:** é o da conexão. `X-Forwarded-For` é ignorado, a menos que o servidor seja configurado com `FORWARD_HEADERS_STRATEGY=native`, atrás de um proxy próprio. Em IPv6, o limite vale para o bloco /64.

## 6. Clientes

| Campo | Tipo | Regra |
|---|---|---|
| `nome` | texto | obrigatório, 1 a 120; pode repetir |
| `telefone` | texto ou `null` | opcional, até 30 na entrada; ver abaixo |
| `email` | texto ou `null` | opcional, até 254, formato de e-mail; gravado em minúsculas; pode repetir |

**Telefone:** a entrada aceita dígitos, espaço, `(`, `)`, `-`, `.` e um `+` no início. É gravado e devolvido só com dígitos, com DDI e sem `+` (8 a 15 dígitos).

| Entrada (contando só os dígitos) | Resultado |
|---|---|
| sem `+`, 10 ou 11 dígitos: `(11) 98765-4321` | acrescenta 55: `5511987654321` |
| sem `+`, 12 ou 13 dígitos começando com 55 | mantém |
| com `+55` e 12 ou 13 dígitos no total | mantém |
| com `+` e outro DDI, 8 a 15 dígitos: `+1 415 555 2671` | mantém: `14155552671` |
| qualquer outra, ou número começando com 0 | 400 em `erros.telefone` |

**Atenção, front:** ao preencher o formulário de edição, coloque `+` antes do telefone recebido. Sem ele, `14155552671` seria entendido como número brasileiro.

**`GET /clientes?busca=mar&pagina=0&tamanho=20`**
- `busca`: opcional, até 100. Procura o trecho em qualquer parte do nome, sem diferenciar maiúsculas (acentos diferenciam). `%` e `_` são texto comum. Vazia equivale a ausente.
- Ordem: nome (sem diferenciar maiúsculas), depois `id`.
- Seleção de cliente no formulário de cobrança: use esta rota com `tamanho=100` e `busca` para filtrar.

**`POST /clientes`** e **`PUT /clientes/{id}`**
```json
{ "nome": "Marcos Lima", "telefone": "(11) 98765-4321", "email": null }
```
**Resposta (Cliente)**
```json
{ "id": 7, "nome": "Marcos Lima", "telefone": "5511987654321", "email": null }
```

## 7. Cobranças

| Campo de entrada | Tipo | Regra |
|---|---|---|
| `clienteId` | inteiro | obrigatório; cliente inexistente ou de outro usuário é 400 `VALIDACAO` em `erros.clienteId` |
| `descricao` | texto | obrigatória, 1 a 200 |
| `valor` | número | obrigatório, 0.01 a 9999999.99, até 2 casas |
| `vencimento` | data | obrigatório, 2000-01-01 a 2100-12-31; pode ser passado |

**`POST /cobrancas`** e **`PUT /cobrancas/{id}`**
```json
{ "clienteId": 7, "descricao": "Instalação elétrica", "valor": 150.00, "vencimento": "2026-12-20" }
```
**Resposta (Cobrança)**
```json
{
  "id": 42,
  "cliente": { "id": 7, "nome": "Marcos Lima", "telefone": "5511987654321" },
  "descricao": "Instalação elétrica",
  "valor": 150.00,
  "vencimento": "2026-12-20",
  "situacao": "ATRASADA",
  "dataPagamento": null
}
```

`situacao` é calculada pelo servidor; o front não recalcula:
- `PAGA`: `dataPagamento` preenchida.
- `ATRASADA`: sem pagamento e `vencimento` antes de hoje.
- `PENDENTE`: sem pagamento e `vencimento` hoje ou depois.

**`GET /cobrancas?situacao=ATRASADA&pagina=0&tamanho=20`**
- `situacao`: opcional, `PAGA`, `ATRASADA` ou `PENDENTE`. Vazia equivale a ausente; outro valor é 400.
- Ordem: em aberto primeiro, por `vencimento` crescente; depois as pagas, por `dataPagamento` decrescente. Desempate por `vencimento` e `id` crescentes.

**Pagamento:** `PUT` e `DELETE` em `/cobrancas/{id}/pagamento` não têm corpo.
- Marcar paga grava a data de hoje. Se já estava paga, responde 200 e mantém a data original.
- Reabrir limpa `dataPagamento`. Se já estava aberta, responde 200 sem mudar nada.
- Cobrança paga pode ser editada e excluída; editar não altera o pagamento.

**Lembrete:** não há rota. O front abre `https://wa.me/{cliente.telefone}?text={mensagem com encodeURIComponent}`, só para cobrança em aberto e com `telefone` diferente de `null`.

## 8. Painel

**`GET /painel`**
```json
{
  "totalAReceber": 450.00,
  "totalAtrasado": 150.00,
  "recebidoNoMes": 1200.00,
  "proximasCobrancas": [
    {
      "id": 42,
      "cliente": { "id": 7, "nome": "Marcos Lima", "telefone": "5511987654321" },
      "descricao": "Instalação elétrica",
      "valor": 150.00,
      "vencimento": "2026-12-20",
      "situacao": "ATRASADA",
      "dataPagamento": null
    }
  ]
}
```

- `totalAReceber`: soma das pendentes e atrasadas. `totalAtrasado` já está incluído nele.
- `recebidoNoMes`: soma das cobranças com `dataPagamento` no mês atual.
- `proximasCobrancas`: até 5 em aberto, **incluindo atrasadas**, por `vencimento` e `id` crescentes.
- Sem dados: totais `0.00` e lista vazia.

## 9. O que a API precisa do banco

Tobias define o restante (nomes de restrições, índices extras).

| Tabela | Colunas |
|---|---|
| `usuario` | `id` bigint identity, `nome` varchar(100), `email` varchar(254), `senha_hash` varchar(100) |
| `cliente` | `id` bigint identity, `usuario_id` bigint, `nome` varchar(120), `telefone` varchar(15) nulo, `email` varchar(254) nulo |
| `cobranca` | `id` bigint identity, `usuario_id` bigint, `cliente_id` bigint, `descricao` varchar(200), `valor` numeric(12,2), `vencimento` date, `data_pagamento` date nulo |

Tudo é `not null`, exceto o que está marcado como nulo. Não há coluna `situacao`.

- `usuario.email` único. O back grava em minúsculas; o banco deve garantir.
- `cobranca` só pode apontar para cliente do mesmo `usuario_id` (chave estrangeira composta).
- Excluir cliente com cobrança deve falhar no banco, sem cascata: é o que protege o 409 em requisições simultâneas.
- A exclusão da conta apaga `cobranca`, `cliente` e `usuario`, nessa ordem, em uma transação feita pelo back.
- `valor` maior que zero, também verificado no banco.
- Consultas a indexar, sempre por `usuario_id`: clientes por nome; cobranças por vencimento e por data de pagamento.
- Sessões e contadores de tentativas ficam na memória da aplicação (um só processo): não precisam de tabela. Reiniciar encerra as sessões.
