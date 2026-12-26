package br.com.cobrai.controller;

import br.com.cobrai.config.SessaoWeb;
import br.com.cobrai.dto.ContaResposta;
import br.com.cobrai.dto.LoginEntrada;
import br.com.cobrai.service.ContaService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Login cria uma sessão; logout apaga a sessão atual. */
@RestController
@RequestMapping("/api/v1/sessoes")
class SessaoController {

    private final ContaService contas;
    private final SessaoWeb sessao;

    SessaoController(ContaService contas, SessaoWeb sessao) {
        this.contas = contas;
        this.sessao = sessao;
    }

    @PostMapping
    ContaResposta entrar(@Valid @RequestBody LoginEntrada entrada, HttpServletRequest requisicao,
            HttpServletResponse resposta) {
        ContaResposta conta = contas.entrar(entrada, requisicao.getRemoteAddr());
        sessao.iniciar(conta.id(), requisicao, resposta);
        return conta;
    }

    @DeleteMapping("/atual")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void sair(HttpServletRequest requisicao, HttpServletResponse resposta) {
        sessao.encerrar(requisicao, resposta);
    }
}
