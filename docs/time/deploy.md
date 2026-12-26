# Publicação: Cobraí

Dono: Boris.

**Nada foi publicado.** Não há hospedagem, domínio, serviço contratado nem custo. Publicar, fazer merge na `main` e contratar qualquer coisa dependem da aprovação do usuário.

| Item | Situação |
|---|---|
| Endereço | nenhum; só `http://localhost:8080` |
| Imagem | construída pelo `Dockerfile`, não enviada a nenhum registro |
| CI | `.github/workflows/ci.yml`: testes e subida da imagem; não publica |
| Custo mensal | zero |

## O que a hospedagem precisa oferecer

- Contêiner Docker com HTTPS e PostgreSQL 16, de preferência na mesma região.
- As variáveis do [README](../../README.md), exceto `POSTGRES_PASSWORD`, no painel de segredos. `COOKIE_SECURE=true` é obrigatório.
- `FORWARD_HEADERS_STRATEGY=native` só se o proxy da hospedagem preencher `X-Forwarded-For` e for o único caminho até a aplicação: com outra entrada, mesmo por rede privada, o IP pode ser forjado e os limites deixam de valer. Atrás de proxy com `none`, todos os visitantes dividem o mesmo limite.
- Papéis e bancos criados antes da primeira subida, com `infra/criar-papeis.sql`.
- Verificação de saúde em `/actuator/health`.
- Uma única instância: sessões e limites de tentativas ficam na memória. Reiniciar desconecta todos.

O `docker-compose.yml` é só para uso local: usa http e atende apenas o próprio computador.

## Antes de publicar

**Pendências que impedem a publicação.** Cada uma precisa ser corrigida ou aceita pelo usuário. Detalhes em [seguranca.md](seguranca.md).

| Pendência | O que fazer | Dono |
|---|---|---|
| **M1.** Conexões lentas tiram o sistema do ar | Publicar só atrás de um proxy que receba o corpo inteiro antes de repassar e limite conexões por IP. Repetir o teste do Trump no ambiente de prévia | Boris |
| **M3.** Não há troca nem recuperação de senha | Troca que peça a senha atual e encerre as outras sessões. Recuperação por e-mail quando houver envio | Alfred e Steve |
| **M4.** Não há backup agendado | Backup diário criptografado, fora do servidor, com restauração testada ([banco.md](banco.md)) | Tobias e Boris |
| **LGPD.** Faltam exportação dos dados, aviso de privacidade e prazo para contas abandonadas | Definir com o usuário e implementar | usuário e time |

**A cada publicação:**

1. CI passando, Garfield aprovado e Trump sem veto.
2. Backup feito na hora.
3. Anotar a versão no ar e criar uma tag Git (`v1.0.0`). A imagem recebe a mesma tag, nunca `latest`.
4. Prévia testada.
5. Aprovação do usuário com versão, destino, mudanças no banco, custo e retorno.
6. Depois de publicar, abrir o endereço e testar cadastro, login, cobrança, painel e logout, e acompanhar os logs nos primeiros minutos.

## Plano de retorno

Se algo essencial falhar, volte primeiro e investigue depois.

1. **Aplicação:** suba de novo a imagem da tag anterior, com as mesmas variáveis. Confira a saúde e o login.
2. **Banco:** as migrations não voltam sozinhas. Cada uma deve funcionar também com a versão anterior da aplicação, para que o passo 1 baste.
3. **Dados corrompidos:** restaure o backup em um banco novo e aponte `DB_URL` para ele, conforme [banco.md](banco.md). O que foi gravado depois do backup se perde: exige aprovação do usuário.
4. **Segredo vazado:** troque a senha no banco e no painel e reinicie a aplicação.

Na primeira publicação não há versão anterior: o retorno é tirar a aplicação do ar.
