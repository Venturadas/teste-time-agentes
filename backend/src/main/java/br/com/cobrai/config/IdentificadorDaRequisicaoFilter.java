package br.com.cobrai.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Dá um identificador a cada requisição e o devolve em X-Request-Id. Quem relatar um erro informa esse
 * número, e com ele achamos as linhas certas no log. É gerado aqui: aceitar o do cliente permitiria
 * escrever qualquer coisa no log.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class IdentificadorDaRequisicaoFilter extends OncePerRequestFilter {

    private static final String CHAVE = "requisicao";

    @Override
    protected void doFilterInternal(HttpServletRequest requisicao, HttpServletResponse resposta, FilterChain cadeia)
            throws ServletException, IOException {
        String id = UUID.randomUUID().toString();
        resposta.setHeader("X-Request-Id", id);
        MDC.put(CHAVE, id);
        try {
            cadeia.doFilter(requisicao, resposta);
        } finally {
            // A thread volta para o pool e atenderá outra pessoa.
            MDC.remove(CHAVE);
        }
    }
}
