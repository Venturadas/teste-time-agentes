package br.com.cobrai.controller;

import br.com.cobrai.config.UsuarioLogado;
import br.com.cobrai.dto.PainelResposta;
import br.com.cobrai.service.PainelService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/painel")
class PainelController {

    private final PainelService painel;

    PainelController(PainelService painel) {
        this.painel = painel;
    }

    @GetMapping
    PainelResposta montar(@AuthenticationPrincipal UsuarioLogado usuario) {
        return painel.montar(usuario.id());
    }
}
