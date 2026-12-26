package br.com.cobrai.dto;

import br.com.cobrai.validacao.TelefoneValido;
import br.com.cobrai.validacao.Textos;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ClienteEntrada(
        @NotNull(message = "Informe o nome.")
        @Size(max = 120, message = "O nome deve ter até 120 caracteres.")
        @Pattern(regexp = Textos.SEM_CONTROLE, message = Textos.MSG_CONTROLE)
        String nome,

        @TelefoneValido
        String telefone,

        @Size(max = 254, message = "O e-mail deve ter até 254 caracteres.")
        @Pattern(regexp = Textos.EMAIL, message = Textos.MSG_EMAIL)
        String email) {

    public ClienteEntrada {
        nome = Textos.limpar(nome);
        telefone = Textos.limpar(telefone);
        email = Textos.limparEmail(email);
    }
}
