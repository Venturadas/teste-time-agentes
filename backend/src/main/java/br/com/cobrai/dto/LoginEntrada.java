package br.com.cobrai.dto;

import br.com.cobrai.validacao.Textos;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record LoginEntrada(
        @NotNull(message = "Informe o e-mail.")
        @Size(max = 254, message = "O e-mail deve ter até 254 caracteres.")
        @Pattern(regexp = Textos.EMAIL, message = Textos.MSG_EMAIL)
        String email,

        @NotEmpty(message = "Informe a senha.")
        @Size(max = 72, message = "A senha deve ter até 72 caracteres.")
        String senha) {

    public LoginEntrada {
        email = Textos.limparEmail(email);
    }

    @Override
    public String toString() {
        return "LoginEntrada[senha oculta]";
    }
}
