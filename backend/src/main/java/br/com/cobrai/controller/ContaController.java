package br.com.cobrai.controller;

import br.com.cobrai.config.SessaoWeb;
import br.com.cobrai.config.UsuarioLogado;
import br.com.cobrai.dto.ContaEntrada;
import br.com.cobrai.dto.ContaResposta;
import br.com.cobrai.dto.ExclusaoContaEntrada;
import br.com.cobrai.service.ContaService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Camada controller: recebe a requisição, valida o formato (@Valid) e devolve a resposta.
 * Nenhuma regra de negócio mora aqui.
 */
@RestController
@RequestMapping("/api/v1/contas")
class ContaController {

    private final ContaService contas;
    private final SessaoWeb sessao;

    ContaController(ContaService contas, SessaoWeb sessao) {
        this.contas = contas;
        this.sessao = sessao;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ContaResposta cadastrar(@Valid @RequestBody ContaEntrada entrada, HttpServletRequest requisicao,
            HttpServletResponse resposta) {
        ContaResposta conta = contas.cadastrar(entrada, requisicao.getRemoteAddr());
        sessao.iniciar(conta.id(), requisicao, resposta);
        return conta;
    }

    @GetMapping("/eu")
    ContaResposta buscar(@AuthenticationPrincipal UsuarioLogado usuario) {
        return contas.buscar(usuario.id());
    }

    /** POST e não DELETE porque a senha vai no corpo, e muitos intermediários descartam corpo de DELETE. */
    @PostMapping("/eu/exclusao")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void excluir(@AuthenticationPrincipal UsuarioLogado usuario, @Valid @RequestBody ExclusaoContaEntrada entrada,
            HttpServletRequest requisicao, HttpServletResponse resposta) {
        contas.excluir(usuario.id(), entrada.senha(), requisicao.getRemoteAddr());
        sessao.encerrar(requisicao, resposta);
    }
}
