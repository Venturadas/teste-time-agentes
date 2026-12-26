package br.com.cobrai.controller;

import br.com.cobrai.config.UsuarioLogado;
import br.com.cobrai.dto.CobrancaEntrada;
import br.com.cobrai.dto.CobrancaResposta;
import br.com.cobrai.dto.FiltroCobrancas;
import br.com.cobrai.dto.PaginaResposta;
import br.com.cobrai.service.CobrancaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/cobrancas")
class CobrancaController {

    private final CobrancaService cobrancas;

    CobrancaController(CobrancaService cobrancas) {
        this.cobrancas = cobrancas;
    }

    @GetMapping
    PaginaResposta<CobrancaResposta> listar(@AuthenticationPrincipal UsuarioLogado usuario,
            @Valid @ModelAttribute FiltroCobrancas filtro) {
        return cobrancas.listar(usuario.id(), filtro);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    CobrancaResposta criar(@AuthenticationPrincipal UsuarioLogado usuario,
            @Valid @RequestBody CobrancaEntrada entrada) {
        return cobrancas.criar(usuario.id(), entrada);
    }

    @GetMapping("/{id}")
    CobrancaResposta buscar(@AuthenticationPrincipal UsuarioLogado usuario, @PathVariable Long id) {
        return cobrancas.buscar(usuario.id(), id);
    }

    @PutMapping("/{id}")
    CobrancaResposta editar(@AuthenticationPrincipal UsuarioLogado usuario, @PathVariable Long id,
            @Valid @RequestBody CobrancaEntrada entrada) {
        return cobrancas.editar(usuario.id(), id, entrada);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void excluir(@AuthenticationPrincipal UsuarioLogado usuario, @PathVariable Long id) {
        cobrancas.excluir(usuario.id(), id);
    }

    /** O pagamento é tratado como parte da cobrança: PUT o cria e DELETE o desfaz. */
    @PutMapping("/{id}/pagamento")
    CobrancaResposta marcarPaga(@AuthenticationPrincipal UsuarioLogado usuario, @PathVariable Long id) {
        return cobrancas.marcarPaga(usuario.id(), id);
    }

    @DeleteMapping("/{id}/pagamento")
    CobrancaResposta reabrir(@AuthenticationPrincipal UsuarioLogado usuario, @PathVariable Long id) {
        return cobrancas.reabrir(usuario.id(), id);
    }
}
