package br.com.cobrai.dto;

import br.com.cobrai.model.Usuario;

public record ContaResposta(Long id, String nome, String email) {

    public static ContaResposta de(Usuario usuario) {
        return new ContaResposta(usuario.getId(), usuario.getNome(), usuario.getEmail());
    }
}
