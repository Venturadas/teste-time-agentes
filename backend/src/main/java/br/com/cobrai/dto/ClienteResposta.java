package br.com.cobrai.dto;

import br.com.cobrai.model.Cliente;

public record ClienteResposta(Long id, String nome, String telefone, String email) {

    public static ClienteResposta de(Cliente cliente) {
        return new ClienteResposta(cliente.getId(), cliente.getNome(), cliente.getTelefone(), cliente.getEmail());
    }
}
