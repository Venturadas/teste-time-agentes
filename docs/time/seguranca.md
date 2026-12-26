# Segurança: Cobraí

Dono: Trump. Auditoria e reteste de 26/12/2026, no JAR de produção, em banco descartável local.

**APROVADO para uso local e commit**, sem falha crítica ou alta. **Ainda não serve para publicar:** antes, cada falha média precisa ser corrigida ou aceita pelo usuário.

## Falhas médias abertas

**M1. Conexões lentas param o sistema** (confirmada) · Boris, com Alfred
- **Local:** `backend/src/main/resources/application.yml`, `server.tomcat` (sem prazo nem limite por IP).
- **Prova:** 220 conexões que declaram um corpo e não o terminam. Sem login, todas as páginas pararam de responder durante os 75 s do teste, inclusive `/actuator/health`. Voltou ao fechar as conexões.
- **Impacto:** um computador tira o serviço do ar, e a hospedagem pode reiniciá-lo por falha de saúde.
- **Correção:** publicar só atrás de um proxy que receba o corpo inteiro antes de repassar e limite conexões por IP. Threads virtuais com prazo de 10 s **não resolveram** no teste (1.000 conexões lentas).
- **Teste:** repetir a prova no ambiente publicado; a página inicial deve responder.

**M3. Não há como trocar nem recuperar a senha** (confirmada) · Alfred e Steve
- **Impacto:** com a senha vazada, só resta excluir a conta e perder os dados. Também não há como encerrar as outras sessões.
- **Correção:** troca de senha que peça a atual e encerre as outras sessões. Recuperação por e-mail, com link de uso único e prazo curto, quando houver envio de e-mail.
- **Teste:** depois da troca, a outra sessão recebe 401.

**M4. Sem backup agendado** (conhecida) · Tobias e Boris
- **Correção:** backup diário criptografado, fora do servidor, com restauração testada, como já pede [deploy.md](deploy.md).

## Falhas baixas abertas

| Falha | Correção | Dono |
|---|---|---|
| B1. O 409 do cadastro revela que o e-mail tem conta. O limite de 10 por hora por IP reduz o abuso | Resposta neutra, quando houver confirmação por e-mail | Alfred |
| B3. Sem limite por conta somando todos os IPs: 60 tentativas vindas de 20 IPs passaram | Alerta ou atraso progressivo por conta, sem bloquear o dono | Alfred |
| B5. Lista de senhas comuns curta (136 linhas): `999999999` e `Senha@123` foram aceitas | Lista de pelo menos 3.000 | Alfred |
| B6. Sessão ativa nunca expira se for usada a cada 2 horas | Prazo máximo, por exemplo 7 dias | Alfred |
| B9. Sessões e contadores em memória: reiniciar desconecta todos e zera os limites | Aceitável com uma instância; com mais, usar armazenamento comum | Alfred |
| B10. Excluir a conta enquanto outra aba exclui clientes que têm cobranças trava as duas transações no banco; ao desfazer uma, a resposta é 500 (3 de 4 repetições forçadas). Nada se perde: a nova tentativa deu 204. Só afeta a própria conta | Chamar `usuarios.travar` no início de `ClienteService.excluir`. Teste: exclusão da conta simultânea a exclusões de clientes termina em 204 | Alfred |
| B11. Cada recusa de excluir cliente com cobrança grava uma linha de aviso do Hibernate, sem limite de ritmo: dá para encher o log | Limitar o tamanho do log na hospedagem ou silenciar `org.hibernate.orm.jdbc.error` | Boris, com Alfred |

## Corrigidas e retestadas

| Falha | Resultado do reteste |
|---|---|
| M2. Criação sem limite | 200 criações simultâneas: 60 aceitas, 140 com 429. No teto, 20 simultâneas: só 1 aceita, total exato de 2.000 clientes e 20.000 cobranças. Leitura, edição e outras contas não são bloqueadas |
| B2. Exclusão da conta durante criações | 12 rodadas: sempre 204, criações com 201 ou 401, nenhum registro restante. Resta o caso B10 |
| B4. Eventos de segurança fora do log | Senha recusada, bloqueios e exclusão registrados, sem senha nem e-mail. IP forjado com texto, tabulação ou 5.000 letras não cria linha nem campo |
| B7. UTF-8 inválido na busca | 400 nas cinco variações testadas |
| B8. Aplicação aberta à rede local | `SERVER_ADDRESS=127.0.0.1` está no README (só leitura) |

A trava nova não causou erro ao excluir a conta durante edição de clientes ou edição, exclusão e pagamento de cobranças. No reteste, acesso entre contas, limite de senha, CSRF e logout continuaram corretos.

**Risco que resta de M2:** o teto é por conta. Quem criar muitas contas, de muitos IPs, ainda ocupa espaço aos poucos; acompanhe o tamanho do banco após publicar.

## Outros riscos

**Configuração perigosa:** com `FORWARD_HEADERS_STRATEGY=native` e a porta acessível sem o proxy por uma rede privada, o IP forjado anulou o limite (40 de 40 tentativas passaram). Use `native` só se o proxy for o único caminho até a aplicação. Dono: Boris.

**LGPD (risco técnico, não parecer jurídico):** faltam exportação dos dados, aviso de privacidade e prazo para contas abandonadas. Resolver antes de publicar.

## O que passou

| Verificação | Resultado |
|---|---|
| Acesso a dados de outra conta: leitura, edição, exclusão, pagamento, `clienteId` alheio, listas e painel | 404 ou 400; dados intactos |
| 15 rotas protegidas sem login | 401 |
| 12 rotas de escrita sem token CSRF, com token errado e com token na URL | 403 |
| Fixação de sessão, reuso após logout, exclusão com outra sessão aberta | identificador trocado; 401 |
| Limite de senha: 60 tentativas simultâneas | 5 por e-mail + IP; 20 por IP |
| Limite de cadastro: 30 simultâneos | 10 aceitos |
| `X-Forwarded-For` forjado: `none`; `native` com o IP real acrescentado pelo proxy; IPv6 no mesmo /64 | 5 aceitas, o resto 429 |
| Tempo de login com e-mail existente e inexistente | 131 e 136 ms |
| Campos extras (`id`, `usuarioId`, `dataPagamento`, `role`) | ignorados |
| XSS no navegador: nome, descrição e URL, em quatro páginas e na janela de exclusão | nada executou |
| `volta` do login com 9 destinos maliciosos | sempre na própria origem |
| Cabeçalhos por GET: CSP, `nosniff`, `X-Frame-Options`, `Referrer-Policy`, HSTS em HTTPS; CORS | presentes; nenhuma origem liberada |
| Cookies com `COOKIE_SECURE=true` | `Secure`, `SameSite=Lax`; sessão `HttpOnly` |
| Actuator | só saúde, sem detalhes |
| Corpo acima de 16 KB, inclusive em blocos; JSON malformado; números enormes | 413 ou 400 |
| Memória: 5.000 visitantes | nenhuma sessão criada |
| Memória: 2.704 logins certos seguidos | cerca de 0,7 KB por sessão, a 27 logins por segundo neste computador |
| Memória: contadores | teto de 20.000 chaves (só leitura do código) |
| Papel `cobrai_app` | não cria, apaga nem esvazia tabelas; não altera o histórico do Flyway |
| Segredos: Gitleaks no histórico e nos arquivos a commitar; valores do `.env` | nada encontrado |
| Docker, Compose e CI (só leitura) | usuário sem root, banco sem porta aberta, actions fixadas por commit |

**Dependências:** consulta manual, não varredura. Os 10 avisos de Spring Framework e Spring Security de 17/12/2026 não atingem as versões usadas (7.1.1 e 7.2.1). Tomcat 11.0.30 e driver PostgreSQL 42.7.15 são os mais recentes de suas linhas no Maven Central.

## Não testado

- Varredura completa de dependências (OSV) e Semgrep: a rede bloqueou os dois serviços.
- Falhas conhecidas nas imagens Docker e no PostgreSQL; a imagem em execução.
- OWASP ZAP, HTTPS e proxy reais, carga distribuída, outros navegadores além do Chromium.
- Esgotar de fato o disco, a memória ou os contadores.

Nenhuma auditoria garante segurança total. Repetir após corrigir as falhas médias e antes de publicar.
