package br.com.cobrai.integracao;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.cobrai.integracao.Navegador.Resposta;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ClienteIT extends BaseIT {

    private static final String ROTA = "/api/v1/clientes";

    @Test
    void criaLeEditaEExclui() {
        Navegador ana = logado();
        Resposta criado = ana.post(ROTA, """
                {"nome": " Marcos Lima ", "telefone": "(11) 98765-4321", "email": "Marcos@X.com", "extra": 1}""");
        assertThat(criado.status()).isEqualTo(201);
        assertThat(criado.corpo()).isEqualTo("""
                {"id":%d,"nome":"Marcos Lima","telefone":"5511987654321","email":"marcos@x.com"}"""
                .formatted(criado.id()));
        String endereco = ROTA + "/" + criado.id();

        // PUT substitui tudo: telefone vazio e e-mail omitido viram null.
        Resposta editado = ana.put(endereco, "{\"nome\": \"Marcos\", \"telefone\": \" \"}");
        assertThat(editado.status()).isEqualTo(200);
        assertThat(ana.get(endereco).corpo()).isEqualTo(editado.corpo())
                .isEqualTo("{\"id\":%d,\"nome\":\"Marcos\",\"telefone\":null,\"email\":null}".formatted(criado.id()));

        assertThat(ana.delete(endereco).status()).isEqualTo(204);
        verificarErro(ana.get(endereco), 404, "NAO_ENCONTRADO");
        verificarErro(ana.delete(endereco), 404, "NAO_ENCONTRADO");
    }

    @Test
    void dadoInvalidoApontaCadaCampo() {
        Resposta resposta = logado().post(ROTA, """
                {"nome": "a\\u0000b", "telefone": "123", "email": "x@y"}""");
        verificarErro(resposta, 400, "VALIDACAO");
        assertThat(resposta.<Object>json("$.erros").toString()).contains("nome", "telefone", "email");
    }

    @Test
    void buscaIgnoraMaiusculasETrataCuringasComoTexto() {
        Navegador ana = logado();
        for (String nome : List.of("Zeca", "ÁLVARO", "maria", "Mário 100%", "a_b", "c\\\\d")) {
            criarCliente(ana, nome);
        }
        assertThat(nomes(ana, "")).containsExactly("a_b", "ÁLVARO", "c\\d", "maria", "Mário 100%", "Zeca");
        assertThat(nomes(ana, "?busca=MAR")).containsExactly("maria");
        assertThat(nomes(ana, "?busca=%C3%A1")).containsExactly("ÁLVARO", "Mário 100%");
        assertThat(nomes(ana, "?busca=%25")).containsExactly("Mário 100%");
        assertThat(nomes(ana, "?busca=_")).containsExactly("a_b");
        assertThat(nomes(ana, "?busca=%5C")).containsExactly("c\\d");
        assertThat(nomes(ana, "?busca=")).hasSize(6);
    }

    @Test
    void paginaComTotaisEPaginaAlemDoFimVazia() {
        Navegador ana = logado();
        for (int i = 0; i < 3; i++) {
            criarCliente(ana, "Cliente " + i);
        }
        Resposta segunda = ana.get(ROTA + "?pagina=1&tamanho=2");
        assertThat(segunda.<List<String>>json("$.itens[*].nome")).containsExactly("Cliente 2");
        assertThat(segunda.<Integer>json("$.totalItens")).isEqualTo(3);
        assertThat(segunda.<Integer>json("$.totalPaginas")).isEqualTo(2);
        Resposta alem = ana.get(ROTA + "?pagina=100000&tamanho=100");
        assertThat(alem.status()).isEqualTo(200);
        assertThat(alem.<List<?>>json("$.itens")).isEmpty();
        assertThat(alem.<Integer>json("$.totalItens")).isEqualTo(3);
    }

    @ParameterizedTest
    @CsvSource({"pagina=-1, pagina", "pagina=100001, pagina", "pagina=abc, pagina", "tamanho=0, tamanho",
            "tamanho=101, tamanho", "busca=%00, busca"})
    void parametroForaDoLimite(String parametro, String campo) {
        Resposta resposta = logado().get(ROTA + "?" + parametro);
        verificarErro(resposta, 400, "VALIDACAO");
        assertThat(resposta.<String>json("$.erros." + campo)).isNotBlank().doesNotContain("java");
    }

    @Test
    void clienteComCobrancaNaoPodeSerExcluido() {
        Navegador ana = logado();
        long cliente = criarCliente(ana, "Marcos");
        long cobranca = criarCobranca(ana, cliente, "Serviço", "10", hoje());
        verificarErro(ana.delete(ROTA + "/" + cliente), 409, "CLIENTE_COM_COBRANCAS");
        ana.delete("/api/v1/cobrancas/" + cobranca);
        assertThat(ana.delete(ROTA + "/" + cliente).status()).isEqualTo(204);
    }

    private static List<String> nomes(Navegador navegador, String parametros) {
        return navegador.get(ROTA + parametros).json("$.itens[*].nome");
    }
}
