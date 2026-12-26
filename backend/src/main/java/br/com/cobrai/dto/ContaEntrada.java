package br.com.cobrai.dto;

import br.com.cobrai.validacao.SenhaNova;
import br.com.cobrai.validacao.Textos;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Camada dto: o que entra e o que sai da API, separado das tabelas.
 * O construtor limpa os textos antes da validação, então os limites valem para o que será gravado.
 */
public record ContaEntrada(
        @NotNull(message = "Informe o nome.")
        @Size(max = 100, message = "O nome deve ter até 100 caracteres.")
        @Pattern(regexp = Textos.SEM_CONTROLE, message = Textos.MSG_CONTROLE)
        String nome,

        @NotNull(message = "Informe o e-mail.")
        @Size(max = 254, message = "O e-mail deve ter até 254 caracteres.")
        @Pattern(regexp = Textos.EMAIL, message = Textos.MSG_EMAIL)
        String email,

        @SenhaNova
        String senha) {

    public ContaEntrada {
        nome = Textos.limpar(nome);
        email = Textos.limparEmail(email);
        // A senha fica como veio: espaço nas pontas pode ser intencional.
    }

    /** O toString padrão de um record mostraria a senha em qualquer log. */
    @Override
    public String toString() {
        return "ContaEntrada[senha oculta]";
    }
}
