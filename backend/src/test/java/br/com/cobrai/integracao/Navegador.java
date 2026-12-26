package br.com.cobrai.integracao;

import com.jayway.jsonpath.JsonPath;
import java.io.IOException;
import java.net.CookieManager;
import java.net.HttpCookie;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.concurrent.atomic.AtomicInteger;

/** Simula um navegador: guarda cookies, envia o token CSRF e tem um IP só seu. */
class Navegador {

    private static final AtomicInteger CONTADOR = new AtomicInteger();

    private final CookieManager cookies = new CookieManager();
    private final HttpClient http = HttpClient.newBuilder().cookieHandler(cookies).build();
    private final String base;
    private String ip;

    Navegador(int porta) {
        this.base = "http://localhost:" + porta;
        int numero = CONTADOR.incrementAndGet();
        // Faixa reservada para testes de rede. IP diferente evita que um teste esgote o limite de outro.
        this.ip = "198.18." + numero / 250 + "." + (numero % 250 + 1);
    }

    Navegador comIp(String ip) {
        this.ip = ip;
        return this;
    }

    Resposta get(String caminho) {
        return enviar("GET", caminho, null);
    }

    Resposta post(String caminho, String json) {
        return enviar("POST", caminho, json);
    }

    Resposta put(String caminho, String json) {
        return enviar("PUT", caminho, json);
    }

    Resposta delete(String caminho) {
        return enviar("DELETE", caminho, null);
    }

    Resposta enviar(String metodo, String caminho, String json) {
        boolean escrita = !metodo.equals("GET");
        if (escrita && cookie("XSRF-TOKEN") == null) {
            get("/api/v1/csrf");
        }
        HttpRequest.Builder requisicao = nova(caminho)
                .method(metodo, json == null ? BodyPublishers.noBody() : BodyPublishers.ofString(json));
        if (escrita) {
            requisicao.header("X-XSRF-TOKEN", cookie("XSRF-TOKEN"));
        }
        if (json != null) {
            requisicao.header("Content-Type", "application/json");
        }
        return enviar(requisicao);
    }

    /** Para os testes que precisam montar a requisição por conta própria. */
    HttpRequest.Builder nova(String caminho) {
        return HttpRequest.newBuilder(URI.create(base + caminho)).header("X-Forwarded-For", ip);
    }

    Resposta enviar(HttpRequest.Builder requisicao) {
        try {
            HttpResponse<String> resposta = http.send(requisicao.build(), BodyHandlers.ofString());
            return new Resposta(resposta);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    String cookie(String nome) {
        return cookies.getCookieStore().getCookies().stream()
                .filter(cookie -> cookie.getName().equals(nome))
                .map(HttpCookie::getValue)
                .findFirst()
                .orElse(null);
    }

    record Resposta(HttpResponse<String> original) {

        int status() {
            return original.statusCode();
        }

        String corpo() {
            return original.body();
        }

        String cabecalho(String nome) {
            return original.headers().firstValue(nome).orElse(null);
        }

        <T> T json(String caminho) {
            return JsonPath.read(corpo(), caminho);
        }

        long id() {
            return this.<Number>json("$.id").longValue();
        }
    }
}
