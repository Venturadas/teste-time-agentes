package br.com.cobrai.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.util.List;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.stereotype.Component;

/** Abre e fecha a sessão do navegador. Separado dos services porque só trata de HTTP. */
@Component
public class SessaoWeb {

    private final SecurityContextRepository contextos;
    private final CsrfTokenRepository tokensCsrf;

    SessaoWeb(SecurityContextRepository contextos, CsrfTokenRepository tokensCsrf) {
        this.contextos = contextos;
        this.tokensCsrf = tokensCsrf;
    }

    public void iniciar(Long usuarioId, HttpServletRequest requisicao, HttpServletResponse resposta) {
        // Descartar a sessão anterior troca o identificador. Assim, um identificador plantado por um
        // atacante antes do login não serve para nada depois dele ("fixação de sessão").
        encerrar(requisicao, resposta);
        SecurityContext contexto = SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                new UsuarioLogado(usuarioId), null, List.of()));
        SecurityContextHolder.setContext(contexto);
        contextos.saveContext(contexto, requisicao, resposta);
    }

    public void encerrar(HttpServletRequest requisicao, HttpServletResponse resposta) {
        invalidar(requisicao);
        SecurityContextHolder.clearContext();
        // Token novo a cada mudança de usuário; o cookie já vai nesta resposta.
        tokensCsrf.saveToken(tokensCsrf.generateToken(requisicao), requisicao, resposta);
    }

    static void invalidar(HttpServletRequest requisicao) {
        HttpSession sessao = requisicao.getSession(false);
        if (sessao == null) {
            return;
        }
        try {
            sessao.invalidate();
        } catch (IllegalStateException e) {
            // Outra requisição do mesmo navegador encerrou a sessão neste instante: já está como queríamos.
        }
    }
}
