package br.com.cobrai.integracao;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.cobrai.integracao.Navegador.Resposta;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ContaIT extends BaseIT {

    @Test
    void cadastroJaEntraENuncaDevolveASenha() {
        Navegador ana = visitante();
        Resposta cadastro = ana.post("/api/v1/contas", """
                {"nome": "  Ana Souza ", "email": " Ana@Exemplo.com ", "senha": "uma-senha-boa"}""");

        assertThat(cadastro.status()).isEqualTo(201);
        assertThat(cadastro.<String>json("$.nome")).isEqualTo("Ana Souza");
        assertThat(cadastro.<String>json("$.email")).isEqualTo("ana@exemplo.com");
        assertThat(cadastro.corpo()).doesNotContain("senha");
        assertThat(ana.get("/api/v1/contas/eu").id()).isEqualTo(cadastro.id());
        assertThat(banco.queryForObject("select senha_hash from usuario", String.class)).startsWith("$2a$11$");
    }

    @Test
    void cadastroInvalidoApontaCadaCampo() {
        Resposta resposta = visitante().post("/api/v1/contas", """
                {"nome": " ", "email": "ana", "senha": "1234567"}""");
        verificarErro(resposta, 400, "VALIDACAO");
        assertThat(resposta.<Object>json("$.erros").toString()).contains("nome", "email", "senha");
    }

    @ParameterizedTest
    @ValueSource(strings = {"12345678", "Senha123", "        ", "ééééééééééééééééééééééééééééééééééééé"})
    void recusaSenhaComumOuLongaDemais(String senha) {
        Resposta resposta = visitante().post("/api/v1/contas", """
                {"nome": "Ana", "email": "ana@exemplo.com", "senha": "%s"}""".formatted(senha));
        verificarErro(resposta, 400, "VALIDACAO");
        assertThat(resposta.<String>json("$.erros.senha")).isNotBlank();
    }

    @Test
    void emailRepetidoDaConflito() {
        cadastrar(visitante(), "ana@exemplo.com");
        Resposta repetido = cadastrar(visitante(), "ANA@exemplo.com");
        verificarErro(repetido, 409, "EMAIL_JA_CADASTRADO");
        assertThat(repetido.<String>json("$.erros.email")).isNotBlank();
    }

    @Test
    void cadastrosSimultaneosDoMesmoEmailCriamUmaSoConta() {
        List<Integer> status = IntStream.range(0, 6).parallel()
                .mapToObj(i -> cadastrar(visitante(), "ana@exemplo.com").status())
                .toList();
        assertThat(status).containsOnlyOnce(201).containsOnly(201, 409);
    }

    @Test
    void loginTrocaASessaoEOTokenELogoutEncerra() {
        String email = novoEmail();
        Navegador ana = visitante();
        cadastrar(ana, email);
        String sessaoAntiga = ana.cookie("COBRAI_SESSAO");
        String tokenAntigo = ana.cookie("XSRF-TOKEN");

        assertThat(entrar(ana, email, SENHA).status()).isEqualTo(200);
        assertThat(ana.cookie("COBRAI_SESSAO")).isNotEqualTo(sessaoAntiga);
        assertThat(ana.cookie("XSRF-TOKEN")).isNotNull().isNotEqualTo(tokenAntigo);
        Resposta comSessaoAntiga = visitante().enviar(visitante().nova("/api/v1/contas/eu")
                .header("Cookie", "COBRAI_SESSAO=" + sessaoAntiga));
        verificarErro(comSessaoAntiga, 401, "NAO_AUTENTICADO");

        assertThat(ana.delete("/api/v1/sessoes/atual").status()).isEqualTo(204);
        verificarErro(ana.get("/api/v1/contas/eu"), 401, "NAO_AUTENTICADO");
        assertThat(ana.delete("/api/v1/sessoes/atual").status()).isEqualTo(204);
    }

    @Test
    void emailInexistenteESenhaErradaDaoAMesmaResposta() {
        String email = novoEmail();
        cadastrar(visitante(), email);
        Resposta senhaErrada = entrar(visitante(), email, "errada");
        Resposta semConta = entrar(visitante(), novoEmail(), "errada");
        verificarErro(senhaErrada, 401, "CREDENCIAIS_INVALIDAS");
        assertThat(semConta.corpo()).isEqualTo(senhaErrada.corpo());
    }

    @Test
    void sextaTentativaDeLoginEBloqueadaMesmoComASenhaCerta() {
        String email = novoEmail();
        cadastrar(visitante(), email);
        Navegador atacante = visitante();
        for (int i = 0; i < 5; i++) {
            verificarErro(entrar(atacante, email, "errada"), 401, "CREDENCIAIS_INVALIDAS");
        }
        Resposta bloqueado = entrar(atacante, email, SENHA);
        verificarErro(bloqueado, 429, "MUITAS_TENTATIVAS");
        assertThat(Integer.parseInt(bloqueado.cabecalho("Retry-After"))).isBetween(1, 900);
        // O dono da conta, em outro IP, continua entrando.
        assertThat(entrar(visitante(), email, SENHA).status()).isEqualTo(200);
    }

    @Test
    void tentativasSimultaneasNaoFuramOLimite() {
        String email = novoEmail();
        cadastrar(visitante(), email);
        String ip = "198.19.0.1";
        List<Integer> status = IntStream.range(0, 15).parallel()
                .mapToObj(i -> entrar(visitante().comIp(ip), email, "errada").status())
                .toList();
        assertThat(status.stream().filter(s -> s == 401)).hasSize(5);
        assertThat(status.stream().filter(s -> s == 429)).hasSize(10);
    }

    @Test
    void decimoPrimeiroCadastroDoMesmoIpEBloqueado() {
        String ip = "198.19.0.2";
        for (int i = 0; i < 10; i++) {
            assertThat(cadastrar(visitante().comIp(ip), novoEmail()).status()).isEqualTo(201);
        }
        Resposta bloqueado = cadastrar(visitante().comIp(ip), novoEmail());
        verificarErro(bloqueado, 429, "MUITAS_TENTATIVAS");
        assertThat(Integer.parseInt(bloqueado.cabecalho("Retry-After"))).isBetween(1, 3600);
    }

    @Test
    void exclusaoExigeSenhaApagaTudoEEncerraTodasAsSessoes() {
        String email = novoEmail();
        Navegador celular = visitante();
        cadastrar(celular, email);
        Navegador computador = visitante();
        entrar(computador, email, SENHA);
        long cliente = criarCliente(celular, "Marcos");
        criarCobranca(celular, cliente, "Serviço", "10", hoje());
        Navegador outraConta = logado();
        criarCliente(outraConta, "Fica");

        Resposta errada = celular.post("/api/v1/contas/eu/exclusao", "{\"senha\": \"errada\"}");
        verificarErro(errada, 400, "SENHA_INCORRETA");
        assertThat(errada.<String>json("$.erros.senha")).isNotBlank();

        assertThat(celular.post("/api/v1/contas/eu/exclusao", "{\"senha\": \"" + SENHA + "\"}").status())
                .isEqualTo(204);
        verificarErro(celular.get("/api/v1/painel"), 401, "NAO_AUTENTICADO");
        verificarErro(computador.get("/api/v1/painel"), 401, "NAO_AUTENTICADO");
        assertThat(banco.queryForObject("select count(*) from cobranca", Integer.class)).isZero();
        assertThat(banco.queryForList("select nome from cliente", String.class)).containsExactly("Fica");
        // Um navegador com sessão morta ainda consegue criar outra conta.
        assertThat(cadastrar(computador, novoEmail()).status()).isEqualTo(201);
    }
}
