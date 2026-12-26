# Escopo: Cobraí

**Objetivo:** ajudar autônomos e pequenos prestadores a saber quem deve, quanto e desde quando, e cobrar pelo WhatsApp com um clique.

**Aprovação:** o usuário pediu a criação direta, com stack e banco à escolha do time. Isso cobre desenvolvimento e banco local. Não cobre publicação, merge na `main` nem nada pago.

## Perfis
- **Visitante:** vê a página inicial, cria conta e entra.
- **Usuário:** vê e altera somente os próprios clientes e cobranças. Cada conta é um espaço isolado. Não há administrador.

## Primeira versão
1. **Conta:** cadastro (nome, e-mail, senha), login, logout e exclusão da própria conta com todos os dados (confirmando a senha).
2. **Clientes:** listar com busca por nome, criar, editar e excluir. Campos: nome, telefone (opcional) e e-mail (opcional). Cliente com cobranças não pode ser excluído (409).
3. **Cobranças:** listar com filtro por situação, criar, editar, excluir, marcar como paga e reabrir. Campos: cliente, descrição, valor e vencimento.
4. **Situação:** `PAGA`, `ATRASADA` ou `PENDENTE`. É calculada pela data de pagamento e pelo vencimento, nunca gravada. "Hoje" usa o fuso America/Sao_Paulo. Vencer hoje ainda é `PENDENTE`.
5. **Painel:** total a receber (pendente + atrasado), total atrasado, recebido no mês atual e as próximas 5 cobranças em aberto por vencimento.
6. **Lembrete:** botão que abre `https://wa.me/` com mensagem pronta. O usuário envia manualmente; nada é enviado pelo sistema.

## Fora desta versão
Pagamento online, plano pago, envio automático, recuperação de senha por e-mail, várias pessoas por conta, recorrência e relatórios.

## Stack
| Parte | Escolha | Motivo |
|---|---|---|
| Back-end | Java 21, Spring Boot 4.2.1, Maven | Preferência do usuário |
| Front-end | HTML, CSS e JS puros, sem build | Preferência do usuário; simples e leve |
| Banco | PostgreSQL 16 + Flyway | Dados relacionais e dinheiro |
| Sessão | Cookie HttpOnly do Spring Security, com CSRF | Mesma origem, sem JWT |

O front fica em `frontend/` e o Maven o copia para `static/` no build. Assim há um só processo, uma só origem e nenhum CORS.
Pacote Java: `br.com.cobrai`. Nomes de domínio, tabelas e campos em português (`usuario`, `cliente`, `cobranca`).

**Hospedagem:** nenhuma por enquanto. O projeto fica pronto para Docker.

## Critérios de aceite
- Fluxo completo funciona no navegador: cadastro, cliente, cobrança, painel, marcar paga, logout.
- Um usuário nunca lê nem altera dados de outro (com teste automático).
- Interface funciona em 320, 768 e 1280 px, sem rolagem horizontal.
- Build e testes passam a partir de um banco vazio.
- Garfield aprova e Trump não veta.
