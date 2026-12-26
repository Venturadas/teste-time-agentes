package br.com.cobrai.integracao;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.cobrai.integracao.Navegador.Resposta;
import java.io.ByteArrayInputStream;
import java.net.http.HttpRequest.BodyPublishers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class SegurancaIT extends BaseIT {

    @ParameterizedTest
    @CsvSource({
            "GET, /api/v1/contas/eu", "POST, /api/v1/contas/eu/exclusao",
            "GET, /api/v1/clientes", "POST, /api/v1/clientes", "GET, /api/v1/clientes/1",
            "PUT, /api/v1/clientes/1", "DELETE, /api/v1/clientes/1",
            "GET, /api/v1/cobrancas", "POST, /api/v1/cobrancas", "GET, /api/v1/cobrancas/1",
            "PUT, /api/v1/cobrancas/1", "DELETE, /api/v1/cobrancas/1",
            "PUT, /api/v1/cobrancas/1/pagamento", "DELETE, /api/v1/cobrancas/1/pagamento",
            "GET, /api/v1/painel"
    })
    void semLoginResponde401(String metodo, String caminho) {
        verificarErro(visitante().enviar(metodo, caminho, null), 401, "NAO_AUTENTICADO");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/v1/contas", "/api/v1/sessoes", "/api/v1/clientes"})
    void escritaSemTokenCsrfResponde403(String caminho) {
        Navegador ana = logado();
        Resposta semToken = ana.enviar(ana.nova(caminho).header("Content-Type", "application/json")
                .POST(BodyPublishers.ofString("{}")));
        verificarErro(semToken, 403, "CSRF_INVALIDO");
        Resposta tokenErrado = ana.enviar(ana.nova(caminho).header("Content-Type", "application/json")
                .header("X-XSRF-TOKEN", "inventado").POST(BodyPublishers.ofString("{}")));
        verificarErro(tokenErrado, 403, "CSRF_INVALIDO");
    }

    @Test
    void cookiesTemAsProtecoesCertas() {
        Navegador ana = visitante();
        assertThat(ana.get("/api/v1/csrf").cabecalho("Set-Cookie"))
                .startsWith("XSRF-TOKEN=").contains("SameSite=Lax").doesNotContain("HttpOnly");
        String sessao = cadastrar(ana, novoEmail()).original().headers().allValues("Set-Cookie").stream()
                .filter(cookie -> cookie.startsWith("COBRAI_SESSAO=")).findFirst().orElseThrow();
        assertThat(sessao).contains("HttpOnly", "SameSite=Lax", "Path=/");
    }

    @Test
    void apiTemCabecalhosDeSegurancaENaoVaiParaCache() {
        Resposta resposta = logado().get("/api/v1/painel");
        assertThat(resposta.cabecalho("Cache-Control")).contains("no-store");
        assertThat(resposta.cabecalho("X-Content-Type-Options")).isEqualTo("nosniff");
        assertThat(resposta.cabecalho("Referrer-Policy")).isEqualTo("same-origin");
        assertThat(resposta.cabecalho("Content-Security-Policy"))
                .contains("default-src 'self'", "frame-ancestors 'none'").doesNotContain("unsafe");
        assertThat(resposta.cabecalho("X-Request-Id")).isNotBlank();
        assertThat(resposta.cabecalho("Strict-Transport-Security")).isNull();
    }

    @Test
    void hstsApareceQuandoHaHttps() {
        Navegador visitante = visitante();
        Resposta resposta = visitante.enviar(visitante.nova("/").header("X-Forwarded-Proto", "https"));
        assertThat(resposta.cabecalho("Strict-Transport-Security")).contains("max-age=31536000");
    }

    @ParameterizedTest
    @CsvSource({
            "/, text/html", "/index.html, text/html", "/entrar.html, text/html", "/cadastro.html, text/html",
            "/painel.html, text/html", "/clientes.html, text/html", "/cobrancas.html, text/html",
            "/conta.html, text/html", "/js/api.js, text/javascript", "/icone.svg, image/svg+xml",
            "/fontes/gabarito.woff2, font/woff2"
    })
    void frontEPublico(String caminho, String tipo) {
        Resposta resposta = visitante().get(caminho);
        assertThat(resposta.status()).isEqualTo(200);
        assertThat(resposta.cabecalho("Content-Type")).startsWith(tipo);
        assertThat(resposta.cabecalho("Cache-Control")).doesNotContain("no-store");
        assertThat(resposta.cabecalho("Content-Security-Policy")).contains("frame-ancestors 'none'");
        assertThat(resposta.cabecalho("X-Content-Type-Options")).isEqualTo("nosniff");
    }

    @Test
    void estaticoVaiComprimidoENaoERepetidoSeNaoMudou() {
        Navegador visitante = visitante();
        Resposta comprimida = visitante.enviar(visitante.nova("/js/api.js").header("Accept-Encoding", "gzip"));
        assertThat(comprimida.cabecalho("Content-Encoding")).isEqualTo("gzip");
        Resposta repetida = visitante.enviar(visitante.nova("/js/api.js")
                .header("If-Modified-Since", comprimida.cabecalho("Last-Modified")));
        assertThat(repetida.status()).isEqualTo(304);
    }

    @Test
    void saudeEPublicaESemDetalhes() {
        Resposta resposta = visitante().get("/actuator/health");
        assertThat(resposta.status()).isEqualTo(200);
        assertThat(resposta.<String>json("$.status")).isEqualTo("UP");
        assertThat(resposta.corpo()).doesNotContain("PostgreSQL");
        assertThat(visitante().get("/actuator/env").status()).isEqualTo(404);
    }

    @Test
    void errosDeRotaSeguemOFormatoUnico() {
        Navegador ana = logado();
        verificarErro(ana.get("/api/v1/nada"), 404, "NAO_ENCONTRADO");
        verificarErro(ana.get("/nada.html"), 404, "NAO_ENCONTRADO");
        verificarErro(ana.get("/error"), 404, "NAO_ENCONTRADO");
        verificarErro(ana.get("//painel"), 400, "REQUISICAO_INVALIDA");
        verificarErro(ana.put("/api/v1/clientes", "{}"), 405, "METODO_NAO_PERMITIDO");
        verificarErro(ana.get("/api/v1/clientes/abc"), 400, "REQUISICAO_INVALIDA");
        verificarErro(ana.post("/api/v1/clientes", "{nome"), 400, "REQUISICAO_INVALIDA");
        verificarErro(ana.enviar(ana.nova("/api/v1/clientes").header("Content-Type", "text/plain")
                .header("X-XSRF-TOKEN", ana.cookie("XSRF-TOKEN"))
                .POST(BodyPublishers.ofString("oi"))), 415, "FORMATO_NAO_SUPORTADO");
    }

    @ParameterizedTest
    @ValueSource(strings = {"%ED%A0%80", "%FF"})
    void parametroQueNaoEUtf8Responde400(String busca) {
        Navegador ana = logado();
        verificarErro(ana.get("/api/v1/clientes?busca=" + busca), 400, "REQUISICAO_INVALIDA");
        // Na escrita sem o cabeçalho do token, quem lê os parâmetros primeiro é o filtro do CSRF.
        verificarErro(ana.enviar(ana.nova("/api/v1/clientes?busca=%FF").POST(BodyPublishers.noBody())),
                400, "REQUISICAO_INVALIDA");
    }

    @Test
    void corpoGrandeResponde413ComOuSemTamanhoDeclarado() {
        Navegador ana = logado();
        String grande = "{\"nome\": \"" + "a".repeat(20_000) + "\"}";
        verificarErro(ana.post("/api/v1/clientes", grande), 413, "CORPO_MUITO_GRANDE");
        // ofInputStream não informa o tamanho: o corpo vai em blocos.
        verificarErro(ana.enviar(ana.nova("/api/v1/clientes").header("Content-Type", "application/json")
                .header("X-XSRF-TOKEN", ana.cookie("XSRF-TOKEN"))
                .POST(BodyPublishers.ofInputStream(() -> new ByteArrayInputStream(grande.getBytes())))),
                413, "CORPO_MUITO_GRANDE");
    }
}
