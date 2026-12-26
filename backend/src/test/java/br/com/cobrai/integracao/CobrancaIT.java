package br.com.cobrai.integracao;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.cobrai.integracao.Navegador.Resposta;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class CobrancaIT extends BaseIT {

    private static final String ROTA = "/api/v1/cobrancas";

    @Test
    void criaEditaPagaReabreEExclui() {
        Navegador ana = logado();
        long marcos = criarCliente(ana, "Marcos");
        long bia = criarCliente(ana, "Bia");
        Resposta criada = ana.post(ROTA, cobranca(marcos, "Instalação elétrica", "150", hoje().minusDays(1)));
        assertThat(criada.status()).isEqualTo(201);
        assertThat(criada.corpo()).isEqualTo("""
                {"id":%d,"cliente":{"id":%d,"nome":"Marcos","telefone":"5511987654321"},\
                "descricao":"Instalação elétrica","valor":150.00,"vencimento":"%s",\
                "situacao":"ATRASADA","dataPagamento":null}"""
                .formatted(criada.id(), marcos, hoje().minusDays(1)));
        String endereco = ROTA + "/" + criada.id();

        Resposta paga = ana.put(endereco + "/pagamento", null);
        assertThat(paga.<String>json("$.situacao")).isEqualTo("PAGA");
        assertThat(paga.<String>json("$.dataPagamento")).isEqualTo(hoje().toString());

        // Pagar de novo mantém a data original.
        banco.update("update cobranca set data_pagamento = date '2026-01-15'");
        assertThat(ana.put(endereco + "/pagamento", null).<String>json("$.dataPagamento")).isEqualTo("2026-01-15");

        // Editar não mexe no pagamento.
        Resposta editada = ana.put(endereco, cobranca(bia, "Reparo", "99.9", hoje()));
        assertThat(editada.<String>json("$.cliente.nome")).isEqualTo("Bia");
        assertThat(editada.corpo()).contains("\"valor\":99.90");
        assertThat(ana.get(endereco).<String>json("$.dataPagamento")).isEqualTo("2026-01-15");

        Resposta reaberta = ana.delete(endereco + "/pagamento");
        assertThat(reaberta.<String>json("$.situacao")).isEqualTo("PENDENTE");
        assertThat(ana.delete(endereco + "/pagamento").corpo()).isEqualTo(reaberta.corpo());

        assertThat(ana.delete(endereco).status()).isEqualTo(204);
        verificarErro(ana.get(endereco), 404, "NAO_ENCONTRADO");
        verificarErro(ana.put(endereco + "/pagamento", null), 404, "NAO_ENCONTRADO");
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "0.00", "-1", "10.999", "0.001", "10000000", "1e30", "1e999999999", "null"})
    void valorForaDasRegras(String valor) {
        Navegador ana = logado();
        long cliente = criarCliente(ana, "Marcos");
        Resposta resposta = ana.post(ROTA, cobranca(cliente, "Serviço", valor, hoje()));
        verificarErro(resposta, 400, "VALIDACAO");
        assertThat(resposta.<String>json("$.erros.valor")).isNotBlank();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "{\"valor\": \"abc\"}", "{\"valor\": \"150.00\"}", "{\"vencimento\": \"2026-02-30\"}",
            "{\"vencimento\": \"20/12/2026\"}", "{\"clienteId\": 1.5}", "[]"
    })
    void tipoErradoEhRequisicaoInvalida(String corpo) {
        verificarErro(logado().post(ROTA, corpo), 400, "REQUISICAO_INVALIDA");
    }

    @Test
    void corpoVazioApontaTodosOsCampos() {
        Resposta resposta = logado().post(ROTA, "{}");
        verificarErro(resposta, 400, "VALIDACAO");
        assertThat(resposta.<Object>json("$.erros").toString())
                .contains("clienteId", "descricao", "valor", "vencimento");
    }

    @Test
    void vencimentoImplausivelERecusado() {
        Navegador ana = logado();
        long cliente = criarCliente(ana, "Marcos");
        Resposta resposta = ana.post(ROTA, cobranca(cliente, "Serviço", "10", hoje().withYear(1999)));
        assertThat(resposta.<String>json("$.erros.vencimento")).isNotBlank();
    }

    @Test
    void listaNaOrdemDoContratoEFiltraPorSituacao() {
        Navegador ana = logado();
        long cliente = criarCliente(ana, "Marcos");
        long antiga = criarCobranca(ana, cliente, "paga antiga", "1", hoje());
        long recente = criarCobranca(ana, cliente, "paga recente", "1", hoje());
        criarCobranca(ana, cliente, "futura", "1", hoje().plusDays(5));
        criarCobranca(ana, cliente, "hoje", "1", hoje());
        criarCobranca(ana, cliente, "vencida", "1", hoje().minusDays(5));
        banco.update("update cobranca set data_pagamento = ? where id = ?", hoje().minusDays(9), antiga);
        banco.update("update cobranca set data_pagamento = ? where id = ?", hoje().minusDays(2), recente);

        assertThat(descricoes(ana, "")).containsExactly("vencida", "hoje", "futura", "paga recente", "paga antiga");
        assertThat(descricoes(ana, "?situacao=")).hasSize(5);
        assertThat(descricoes(ana, "?situacao=ATRASADA")).containsExactly("vencida");
        assertThat(descricoes(ana, "?situacao=PENDENTE")).containsExactly("hoje", "futura");
        assertThat(descricoes(ana, "?situacao=PAGA")).containsExactly("paga recente", "paga antiga");
        assertThat(ana.get(ROTA + "?situacao=PAGA&tamanho=1").<Integer>json("$.totalItens")).isEqualTo(2);
        Resposta invalida = ana.get(ROTA + "?situacao=OUTRA");
        verificarErro(invalida, 400, "VALIDACAO");
        assertThat(invalida.<String>json("$.erros.situacao")).isEqualTo("Valor inválido.");
    }

    @Test
    void painelSomaAbertasAtrasadasERecebidasNoMes() {
        Navegador ana = logado();
        assertThat(ana.get("/api/v1/painel").corpo()).isEqualTo(
                "{\"totalAReceber\":0.00,\"totalAtrasado\":0.00,\"recebidoNoMes\":0.00,\"proximasCobrancas\":[]}");

        long cliente = criarCliente(ana, "Marcos");
        criarCobranca(ana, cliente, "atrasada", "150.10", hoje().minusDays(1));
        for (int dia = 0; dia < 5; dia++) {
            criarCobranca(ana, cliente, "aberta " + dia, "100", hoje().plusDays(dia));
        }
        long paga = criarCobranca(ana, cliente, "paga agora", "30.05", hoje());
        ana.put(ROTA + "/" + paga + "/pagamento", null);
        long outroMes = criarCobranca(ana, cliente, "paga mês passado", "999", hoje());
        banco.update("update cobranca set data_pagamento = ? where id = ?",
                hoje().withDayOfMonth(1).minusDays(1), outroMes);
        // Dados de outra conta não entram na soma.
        Navegador bia = logado();
        criarCobranca(bia, criarCliente(bia, "Outro"), "alheia", "5000", hoje());

        Resposta painel = ana.get("/api/v1/painel");
        assertThat(painel.corpo()).startsWith(
                "{\"totalAReceber\":650.10,\"totalAtrasado\":150.10,\"recebidoNoMes\":30.05,");
        assertThat(painel.<List<String>>json("$.proximasCobrancas[*].descricao"))
                .containsExactly("atrasada", "aberta 0", "aberta 1", "aberta 2", "aberta 3");
    }

    private static List<String> descricoes(Navegador navegador, String parametros) {
        return navegador.get(ROTA + parametros).json("$.itens[*].descricao");
    }
}
