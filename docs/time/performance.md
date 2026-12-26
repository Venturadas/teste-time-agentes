# Performance: Cobraí

**APROVADO.** Medido por Garfield em 26/12/2026. Todas as metas foram atingidas, sem exceções.

JAR medido (SHA-256): `016cfcd8…9aac`.

## 1. Resultado

| Métrica | Meta | Medido | Situação |
|---|---|---|---|
| Lighthouse Performance, celular: inicial / entrar / painel | ≥ 90 | 100 / 100 / 100 | OK |
| Lighthouse Acessibilidade | ≥ 95 | 100 / 100 / 100 | OK |
| Lighthouse Boas práticas | ≥ 95 | 96 / 96 / 100 | OK |
| LCP | < 2,5 s | 0,91 / 0,91 / 1,50 s | OK |
| CLS | < 0,1 | 0 / 0 / 0 | OK |
| TBT | < 200 ms | 0 / 0 / 0 ms | OK |
| JS inicial compactado (com cabeçalhos HTTP) | ≤ 50 KB | 4,3 / 9,9 / 12,8 KB | OK |
| API, leitura simples (pior p95) | < 200 ms | 13,8 ms | OK |
| API, listagem e painel (pior p95) | < 500 ms | 28,4 ms | OK |
| Consulta frequente no banco (pior) | < 50 ms | 1,0 ms | OK |
| Memória no contêiner | limite de 512 MB | 333 MiB após a carga leve; 351 MiB com 20 conexões | OK |

Lighthouse: mediana de 3 execuções, na ordem inicial / entrar / painel logado. O painel foi medido com o cache do navegador vazio. A tela de cobranças, medida à parte, teve 100 nas três notas e LCP de 1,51 s.

## 2. API

JAR em contêiner de 512 MB, 5 conexões, 500 requisições por rota após 200 de aquecimento, sem nenhum erro. Tempos em ms.

| Rota | p50 | p95 |
|---|---|---|
| `/contas/eu` | 7,3 | 13,8 |
| `/clientes/{id}` | 5,6 | 9,8 |
| `/cobrancas/{id}` | 6,2 | 11,3 |
| `/painel` | 7,9 | 15,1 |
| `/cobrancas` | 7,6 | 15,1 |
| `/cobrancas?tamanho=100` | 9,0 | 14,2 |
| `/cobrancas?situacao=PAGA` | 6,8 | 12,6 |
| `/cobrancas?situacao=ATRASADA` | 5,8 | 9,7 |
| `/cobrancas?situacao=PENDENTE` | 5,9 | 9,6 |
| `/cobrancas?tamanho=100&pagina=49` (última página) | 15,8 | 28,4 |
| `/clientes` | 5,7 | 9,9 |
| `/clientes?tamanho=100` | 6,5 | 11,2 |
| `/clientes?busca=mar&tamanho=100` | 5,0 | 9,0 |

Com 20 conexões, o pior p95 entre as listagens foi 103,5 ms, na última página de cobranças. O login leva cerca de 130 ms por causa do BCrypt, que é lento de propósito.

**Sem N+1:** o log do banco mostrou 3 consultas por listagem ou painel, com 20 ou 100 itens. Uma delas é a conferência de que a conta ainda existe.

## 3. Banco

`EXPLAIN (ANALYZE, BUFFERS)`, segunda execução, dados em memória.

| Consulta | Tempo |
|---|---|
| Lista de cobranças, primeira página | 0,36 ms |
| Contagem da lista | 0,52 ms |
| Atrasadas | 0,08 ms |
| Pagas | 0,10 ms |
| Somas do painel | 1,03 ms |
| Próximas 5 | 0,03 ms |
| Lista de clientes | 0,06 ms |
| Busca de cliente por trecho | 0,49 ms |
| Última página de cobranças (`OFFSET 4900`) | 10,7 ms |

Todas usam índice por `usuario_id`. A exceção parcial é a última página, que também lê a tabela `cliente` inteira (ver seção 5).

## 4. Compactação, cache e início

- **Gzip:** ativo em HTML, CSS, JS e JSON acima de 1 KB. A lista com 100 cobranças trafega 3,4 KB.
- **Páginas, CSS e JS:** `no-cache` com `Last-Modified`. O `js/api.js` revalidado respondeu 304 sem corpo.
- **Fonte:** cache público de 30 dias, WOFF2 de 32,8 KB.
- **API:** `no-store`. Nenhuma resposta da API vista vai para cache público.
- **Início:** 8,2 s no contêiner (uma medição) e 6,8 a 7,1 s fora dele (três medições), com as migrations já aplicadas. Só incomoda em hospedagem que suspende o serviço.
- **Memória:** pico de 401 MiB, incluindo cache de arquivos, sem falha por limite. Os 512 MB do `docker-compose.yml` bastam; não reduza sem medir de novo.

## 5. Problemas

Nenhum reprova. Os ganhos abaixo são estimativas.

| Dono | Evidência | Recomendação |
|---|---|---|
| Steve | Visitante em `index.html` e `entrar.html`: o 401 esperado de `GET /contas/eu` (`frontend/js/api.js`, `contaSeLogado`) aparece como erro no console e tira 4 pontos de Boas práticas | Opcional. Só mudar se o contrato ganhar uma forma de saber se há sessão sem 401. Ganho: 96 para 100 |
| Steve | `painel.html`: os módulos importados só são descobertos depois de baixar `painel.js` | Opcional: `<link rel="modulepreload">` para os quatro módulos. Ganho: até uma ida e volta de rede antes dos dados |
| Tobias | Última página de uma conta com 5.000 cobranças: leitura completa de `cliente` (8.460 linhas) e ordenação de 5.000 linhas, 10,7 ms | Nada agora. Medir de novo se a tabela `cliente` crescer muito |

Alfred e Boris: nenhum problema.

## 6. Como foi medido

- **Ambiente:** Linux, 4 CPUs, 16 GB; PostgreSQL 16 local; aplicação, banco e gerador de carga na mesma máquina.
- **Dados:** banco descartável com 200 contas, 8.460 clientes e 100.122 cobranças. A conta medida tem 500 clientes e 5.000 cobranças, 978 em aberto.
- **Contêiner:** `eclipse-temurin:21-jre-alpine` com `--memory 512m --memory-swap 512m` e `java -XX:MaxRAMPercentage=70 -jar`, os mesmos parâmetros do `Dockerfile`, com o JAR montado.
- **Lighthouse:** 13.9.1, perfil de celular padrão (rede e CPU lentas simuladas), Chromium 159 com `--headless --no-sandbox`, contra o JAR fora do contêiner com `-Xmx358m`.
- **Carga:** script em Node com conexões reaproveitadas e gzip.

## 7. Não medido

- **INP:** exige usuários reais. O TBT é só um sinal.
- **HTTPS, HTTP/2 e rede real:** o teste foi em `http://localhost`. Nenhuma auditoria falhou por falta de HTTPS, então nada precisou ser ignorado.
- **Imagem final do `Dockerfile`:** não foi construída. Usei a imagem base já presente na máquina, com versão menos específica que a do `Dockerfile`.
- **Escrita sob carga, uso prolongado e CPU limitada:** não testados. Hospedagem com menos de 4 CPUs terá início e API mais lentos.
