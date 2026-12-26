package br.com.cobrai.integracao;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.cobrai.integracao.Navegador.Resposta;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

/** Limites de criação e exclusão da conta com outras requisições em andamento. */
class LimiteDaContaIT extends BaseIT {

    private static final String CLIENTE = "{\"nome\": \"Novo\"}";

    @Test
    void tetoDeClientesValeComRequisicoesSimultaneas() {
        Navegador ana = logado();
        preencherClientes(ana, 1_999);

        List<Resposta> respostas = aoMesmoTempo(10, () -> ana.post("/api/v1/clientes", CLIENTE));

        assertThat(respostas).extracting(Resposta::status).containsOnlyOnce(201).containsOnly(201, 409);
        assertThat(banco.queryForObject("select count(*) from cliente", Integer.class)).isEqualTo(2_000);
        Resposta recusada = ana.post("/api/v1/clientes", CLIENTE);
        verificarErro(recusada, 409, "LIMITE_DA_CONTA");
        assertThat(recusada.<String>json("$.detail")).contains("2.000 clientes");
        // O teto é por conta, e editar continua permitido.
        assertThat(logado().post("/api/v1/clientes", CLIENTE).status()).isEqualTo(201);
        long id = ana.get("/api/v1/clientes?tamanho=1").<Number>json("$.itens[0].id").longValue();
        assertThat(ana.put("/api/v1/clientes/" + id, CLIENTE).status()).isEqualTo(200);
    }

    @Test
    void tetoDeCobrancasValeComRequisicoesSimultaneas() {
        Navegador ana = logado();
        long cliente = criarCliente(ana, "Marcos");
        banco.update("""
                insert into cobranca (usuario_id, cliente_id, descricao, valor, vencimento)
                select usuario_id, id, 'x', 1, current_date from cliente, generate_series(1, 19999)""");
        String nova = cobranca(cliente, "Nova", "10", hoje());

        List<Resposta> respostas = aoMesmoTempo(10, () -> ana.post("/api/v1/cobrancas", nova));

        assertThat(respostas).extracting(Resposta::status).containsOnlyOnce(201).containsOnly(201, 409);
        Resposta recusada = ana.post("/api/v1/cobrancas", nova);
        verificarErro(recusada, 409, "LIMITE_DA_CONTA");
        assertThat(recusada.<String>json("$.detail")).contains("20.000 cobranças");
    }

    @Test
    void maisDe60CriacoesPorMinutoResponde429() {
        Navegador ana = logado();
        long cliente = criarCliente(ana, "Marcos");
        String nova = cobranca(cliente, "Nova", "10", hoje());
        for (int i = 1; i < 60; i++) {
            assertThat(ana.post("/api/v1/cobrancas", nova).status()).isEqualTo(201);
        }
        Resposta barrada = ana.post("/api/v1/clientes", CLIENTE);
        verificarErro(barrada, 429, "MUITAS_TENTATIVAS");
        assertThat(Integer.parseInt(barrada.cabecalho("Retry-After"))).isBetween(1, 60);
        assertThat(ana.get("/api/v1/painel").status()).isEqualTo(200);
    }

    @RepeatedTest(5)
    void excluirAContaDuranteCriacoesNuncaDaErroInterno() {
        String email = novoEmail();
        Navegador celular = visitante();
        cadastrar(celular, email);
        Navegador computador = visitante();
        entrar(computador, email, SENHA);
        long cliente = criarCliente(computador, "Marcos");
        String nova = cobranca(cliente, "Nova", "10", hoje());

        CompletableFuture<Resposta> exclusao = CompletableFuture.supplyAsync(
                () -> celular.post("/api/v1/contas/eu/exclusao", "{\"senha\": \"" + SENHA + "\"}"));
        // Cria sem parar até a exclusão terminar; o ritmo máximo por minuto limita a quantidade.
        List<Resposta> criacoes = aoMesmoTempo(55, () -> {
            pausar();
            return computador.post("/api/v1/cobrancas", nova);
        });

        assertThat(exclusao.join().status()).isEqualTo(204);
        assertThat(criacoes).extracting(Resposta::status).isSubsetOf(201, 401);
        assertThat(banco.queryForObject("select count(*) from usuario", Integer.class)).isZero();
        assertThat(banco.queryForObject("select count(*) from cobranca", Integer.class)).isZero();
    }

    private void preencherClientes(Navegador navegador, int quantidade) {
        banco.update("insert into cliente (usuario_id, nome) select ?, 'x' from generate_series(1, ?)",
                navegador.get("/api/v1/contas/eu").id(), quantidade);
    }

    /** Espalha as criações pelos cerca de 150 ms que a conferência da senha leva. */
    private static void pausar() {
        try {
            Thread.sleep((long) (Math.random() * 250));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static List<Resposta> aoMesmoTempo(int vezes, Supplier<Resposta> acao) {
        try (ExecutorService threads = Executors.newFixedThreadPool(vezes)) {
            List<CompletableFuture<Resposta>> envios = IntStream.range(0, vezes)
                    .mapToObj(i -> CompletableFuture.supplyAsync(acao, threads))
                    .toList();
            return envios.stream().map(CompletableFuture::join).toList();
        }
    }
}
