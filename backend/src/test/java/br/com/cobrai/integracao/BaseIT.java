package br.com.cobrai.integracao;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.cobrai.integracao.Navegador.Resposta;
import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Sobe a aplicação inteira em uma porta livre, com o PostgreSQL de testes, e fala com ela por HTTP.
 * O endereço do banco fica nas propriedades do teste, que vencem qualquer variável de ambiente:
 * DB_URL (o banco de uso) nunca é usada aqui.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://localhost:5432/cobrai_teste}",
        "server.servlet.session.cookie.secure=false",
        // Os testes chegam de 127.0.0.1 e fingem ser um proxy, para cada Navegador ter o próprio IP.
        "server.forward-headers-strategy=native"
})
abstract class BaseIT {

    static final String SENHA = "uma-senha-boa";

    @LocalServerPort
    int porta;

    @Autowired
    JdbcTemplate banco;

    @Autowired
    Clock relogio;

    /** Segunda trava: nada é apagado se o banco conectado não for de teste. */
    @BeforeEach
    void limparBancoDeTeste() {
        String nome = banco.queryForObject("select current_database()", String.class);
        assertThat(nome).as("banco usado nos testes").endsWith("_teste");
        banco.update("delete from cobranca");
        banco.update("delete from cliente");
        banco.update("delete from usuario");
    }

    LocalDate hoje() {
        return LocalDate.now(relogio);
    }

    Navegador visitante() {
        return new Navegador(porta);
    }

    /** Navegador já logado em uma conta nova. */
    Navegador logado() {
        Navegador navegador = visitante();
        assertThat(cadastrar(navegador, novoEmail()).status()).isEqualTo(201);
        return navegador;
    }

    static String novoEmail() {
        return UUID.randomUUID() + "@exemplo.com";
    }

    static Resposta cadastrar(Navegador navegador, String email) {
        return navegador.post("/api/v1/contas", """
                {"nome": "Ana Souza", "email": "%s", "senha": "%s"}""".formatted(email, SENHA));
    }

    static Resposta entrar(Navegador navegador, String email, String senha) {
        return navegador.post("/api/v1/sessoes", """
                {"email": "%s", "senha": "%s"}""".formatted(email, senha));
    }

    static long criarCliente(Navegador navegador, String nome) {
        Resposta resposta = navegador.post("/api/v1/clientes", """
                {"nome": "%s", "telefone": "(11) 98765-4321"}""".formatted(nome));
        assertThat(resposta.status()).isEqualTo(201);
        return resposta.id();
    }

    static String cobranca(long clienteId, String descricao, String valor, LocalDate vencimento) {
        return """
                {"clienteId": %d, "descricao": "%s", "valor": %s, "vencimento": "%s"}"""
                .formatted(clienteId, descricao, valor, vencimento);
    }

    static long criarCobranca(Navegador navegador, long clienteId, String descricao, String valor,
            LocalDate vencimento) {
        Resposta resposta = navegador.post("/api/v1/cobrancas", cobranca(clienteId, descricao, valor, vencimento));
        assertThat(resposta.status()).isEqualTo(201);
        return resposta.id();
    }

    static void verificarErro(Resposta resposta, int status, String codigo) {
        assertThat(resposta.status()).as(resposta.corpo()).isEqualTo(status);
        assertThat(resposta.cabecalho("Content-Type")).startsWith("application/problem+json");
        assertThat(resposta.<String>json("$.codigo")).isEqualTo(codigo);
        assertThat(resposta.<Object>json("$.erros")).isNotNull();
        assertThat(resposta.<Integer>json("$.status")).isEqualTo(status);
    }
}
