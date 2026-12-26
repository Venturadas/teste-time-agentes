package br.com.cobrai.controller;

import br.com.cobrai.config.UsuarioLogado;
import br.com.cobrai.dto.ClienteEntrada;
import br.com.cobrai.dto.ClienteResposta;
import br.com.cobrai.dto.FiltroClientes;
import br.com.cobrai.dto.PaginaResposta;
import br.com.cobrai.service.ClienteService;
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
@RequestMapping("/api/v1/clientes")
class ClienteController {

    private final ClienteService clientes;

    ClienteController(ClienteService clientes) {
        this.clientes = clientes;
    }

    /** ModelAttribute junta os parâmetros da URL no record, já validados. */
    @GetMapping
    PaginaResposta<ClienteResposta> listar(@AuthenticationPrincipal UsuarioLogado usuario,
            @Valid @ModelAttribute FiltroClientes filtro) {
        return clientes.listar(usuario.id(), filtro);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ClienteResposta criar(@AuthenticationPrincipal UsuarioLogado usuario, @Valid @RequestBody ClienteEntrada entrada) {
        return clientes.criar(usuario.id(), entrada);
    }

    @GetMapping("/{id}")
    ClienteResposta buscar(@AuthenticationPrincipal UsuarioLogado usuario, @PathVariable Long id) {
        return clientes.buscar(usuario.id(), id);
    }

    @PutMapping("/{id}")
    ClienteResposta editar(@AuthenticationPrincipal UsuarioLogado usuario, @PathVariable Long id,
            @Valid @RequestBody ClienteEntrada entrada) {
        return clientes.editar(usuario.id(), id, entrada);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void excluir(@AuthenticationPrincipal UsuarioLogado usuario, @PathVariable Long id) {
        clientes.excluir(usuario.id(), id);
    }
}
