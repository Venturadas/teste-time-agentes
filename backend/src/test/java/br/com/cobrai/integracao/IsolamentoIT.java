package br.com.cobrai.integracao;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.cobrai.integracao.Navegador.Resposta;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** O critério mais importante do escopo: ninguém lê nem altera dados de outra conta. */
class IsolamentoIT extends BaseIT {

    private Navegador ana;
    private Navegador intrusa;
    private long clienteDaAna;
    private long cobrancaDaAna;

    @BeforeEach
    void criarContas() {
        ana = logado();
        clienteDaAna = criarCliente(ana, "Cliente da Ana");
        cobrancaDaAna = criarCobranca(ana, clienteDaAna, "Cobrança da Ana", "100", hoje());
        intrusa = logado();
    }

    @Test
    void clienteAlheioRespondeComoInexistente() {
        String endereco = "/api/v1/clientes/" + clienteDaAna;
        List<Map<String, Object>> antes = banco.queryForList("select * from cliente");

        Resposta alheio = intrusa.get(endereco);
        verificarErro(alheio, 404, "NAO_ENCONTRADO");
        Resposta inexistente = intrusa.get("/api/v1/clientes/999999999");
        assertThat(alheio.corpo().replace(endereco, "")).isEqualTo(
                inexistente.corpo().replace("/api/v1/clientes/999999999", ""));
        verificarErro(intrusa.put(endereco, "{\"nome\": \"Invadido\"}"), 404, "NAO_ENCONTRADO");
        verificarErro(intrusa.delete(endereco), 404, "NAO_ENCONTRADO");

        assertThat(banco.queryForList("select * from cliente")).isEqualTo(antes);
    }

    @Test
    void cobrancaAlheiaRespondeComoInexistente() {
        String endereco = "/api/v1/cobrancas/" + cobrancaDaAna;
        long clienteDaIntrusa = criarCliente(intrusa, "Meu cliente");
        List<Map<String, Object>> antes = banco.queryForList("select * from cobranca");

        verificarErro(intrusa.get(endereco), 404, "NAO_ENCONTRADO");
        verificarErro(intrusa.put(endereco, cobranca(clienteDaIntrusa, "Invadida", "1", hoje())),
                404, "NAO_ENCONTRADO");
        verificarErro(intrusa.put(endereco + "/pagamento", null), 404, "NAO_ENCONTRADO");
        verificarErro(intrusa.delete(endereco), 404, "NAO_ENCONTRADO");
        assertThat(banco.queryForList("select * from cobranca")).isEqualTo(antes);

        ana.put(endereco + "/pagamento", null);
        verificarErro(intrusa.delete(endereco + "/pagamento"), 404, "NAO_ENCONTRADO");
        assertThat(ana.get(endereco).<String>json("$.situacao")).isEqualTo("PAGA");
    }

    @Test
    void naoCriaNemMoveCobrancaParaClienteAlheio() {
        Resposta criacao = intrusa.post("/api/v1/cobrancas", cobranca(clienteDaAna, "Invasão", "1", hoje()));
        verificarErro(criacao, 400, "VALIDACAO");
        assertThat(criacao.<String>json("$.erros.clienteId")).isNotBlank();
        assertThat(criacao.corpo()).doesNotContain("Cliente da Ana");

        long propria = criarCobranca(intrusa, criarCliente(intrusa, "Meu"), "Minha", "1", hoje());
        Resposta edicao = intrusa.put("/api/v1/cobrancas/" + propria, cobranca(clienteDaAna, "Minha", "1", hoje()));
        verificarErro(edicao, 400, "VALIDACAO");
        assertThat(edicao.<String>json("$.erros.clienteId")).isNotBlank();
    }

    @Test
    void listasEPainelMostramSoOsPropriosDados() {
        assertThat(intrusa.get("/api/v1/clientes?busca=Ana").<Integer>json("$.totalItens")).isZero();
        assertThat(intrusa.get("/api/v1/cobrancas").<Integer>json("$.totalItens")).isZero();
        assertThat(intrusa.get("/api/v1/painel").<List<?>>json("$.proximasCobrancas")).isEmpty();
    }
}
