package br.com.cobrai.config;

import br.com.cobrai.repository.UsuarioRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Encerra sessões de contas excluídas. A pessoa pode excluir a conta no celular com o computador ainda
 * logado; conferir a cada chamada (busca pela chave primária) cobre todas as sessões de uma vez.
 */
class ContaExcluidaFilter extends OncePerRequestFilter {

    private final UsuarioRepository usuarios;

    ContaExcluidaFilter(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    /** Páginas, CSS e JavaScript são públicos: não precisam consultar o banco. */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest requisicao) {
        return !requisicao.getServletPath().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest requisicao, HttpServletResponse resposta, FilterChain cadeia)
            throws ServletException, IOException {
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacao != null && autenticacao.getPrincipal() instanceof UsuarioLogado usuario
                && !usuarios.existsById(usuario.id())) {
            SessaoWeb.invalidar(requisicao);
            // Daqui em diante é um visitante: rotas públicas funcionam e as demais respondem 401.
            SecurityContextHolder.clearContext();
        }
        cadeia.doFilter(requisicao, resposta);
    }
}
