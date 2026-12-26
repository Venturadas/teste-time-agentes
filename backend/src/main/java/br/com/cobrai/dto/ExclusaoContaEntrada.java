package br.com.cobrai.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

public record ExclusaoContaEntrada(
        @NotEmpty(message = "Informe a senha.")
        @Size(max = 72, message = "A senha deve ter até 72 caracteres.")
        String senha) {

    @Override
    public String toString() {
        return "ExclusaoContaEntrada[senha oculta]";
    }
}
