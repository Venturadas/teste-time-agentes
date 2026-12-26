package br.com.cobrai.config;

import br.com.cobrai.erro.CodigoErro;
import br.com.cobrai.erro.RespostaDeErro;
import br.com.cobrai.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.LogoutConfigurer;
import org.springframework.security.config.annotation.web.configurers.RequestCacheConfigurer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;

/** Quem pode acessar cada rota e quais proteções o navegador deve aplicar. */
@Configuration
class SegurancaConfig {

    /** Só arquivos da própria origem, sem script ou estilo dentro do HTML: um texto malicioso não executa. */
    private static final String CSP = "default-src 'self'; script-src 'self'; style-src 'self'; font-src 'self'; "
            + "img-src 'self'; connect-src 'self'; form-action 'self'; base-uri 'none'; object-src 'none'; "
            + "frame-ancestors 'none'";

    @Bean
    SecurityFilterChain filtros(HttpSecurity http, RespostaDeErro respostaDeErro, UsuarioRepository usuarios,
            SecurityContextRepository contextos, CsrfTokenRepository tokensCsrf) throws Exception {
        return http
                .authorizeHttpRequests(rotas -> rotas
                        .requestMatchers(HttpMethod.GET, "/api/v1/csrf").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/contas", "/api/v1/sessoes").permitAll()
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/sessoes/atual").permitAll()
                        // Rota nova da API nasce protegida, mesmo que alguém esqueça de listá-la aqui.
                        .requestMatchers("/api/**").authenticated()
                        // Fora da API só existem as páginas do front e /actuator/health.
                        .anyRequest().permitAll())
                .csrf(csrf -> csrf
                        .csrfTokenRepository(tokensCsrf)
                        // Compara o cabeçalho X-XSRF-TOKEN com o cookie. Outro site consegue fazer o
                        // navegador enviar o cookie, mas não consegue lê-lo para montar o cabeçalho.
                        .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler()))
                .securityContext(contexto -> contexto.securityContextRepository(contextos))
                .addFilterBefore(new ContaExcluidaFilter(usuarios), AnonymousAuthenticationFilter.class)
                .exceptionHandling(erros -> erros
                        .authenticationEntryPoint((requisicao, resposta, erro) ->
                                respostaDeErro.escrever(requisicao, resposta, CodigoErro.NAO_AUTENTICADO))
                        // Não há perfis de acesso: o único 403 possível é o do CSRF.
                        .accessDeniedHandler((requisicao, resposta, erro) ->
                                respostaDeErro.escrever(requisicao, resposta, CodigoErro.CSRF_INVALIDO)))
                // Login e logout são rotas nossas, em JSON.
                .logout(LogoutConfigurer::disable)
                // Sem isto, cada 401 criaria uma sessão só para lembrar a página pedida.
                .requestCache(RequestCacheConfigurer::disable)
                // nosniff, X-Frame-Options, no-store e HSTS (só em HTTPS) já vêm ligados no Spring Security.
                .headers(cabecalhos -> cabecalhos
                        .contentSecurityPolicy(csp -> csp.policyDirectives(CSP))
                        .referrerPolicy(referencia -> referencia.policy(ReferrerPolicy.SAME_ORIGIN)))
                .build();
    }

    @Bean
    SecurityContextRepository contextos() {
        return new HttpSessionSecurityContextRepository();
    }

    /** Cookie XSRF-TOKEN legível por JavaScript de propósito: o front o copia para o cabeçalho. */
    @Bean
    CsrfTokenRepository tokensCsrf(@Value("${server.servlet.session.cookie.secure}") boolean cookieSeguro) {
        CookieCsrfTokenRepository repositorio = CookieCsrfTokenRepository.withHttpOnlyFalse();
        repositorio.setCookieCustomizer(cookie -> cookie.secure(cookieSeguro).sameSite("Lax").path("/"));
        return repositorio;
    }

    /**
     * BCrypt é lento de propósito: cada teste de senha custa caro a quem roubar o banco.
     * Custo 11 faz 2.048 rodadas; o mínimo recomendado é 10.
     */
    @Bean
    PasswordEncoder codificadorDeSenha() {
        return new BCryptPasswordEncoder(11);
    }
}
