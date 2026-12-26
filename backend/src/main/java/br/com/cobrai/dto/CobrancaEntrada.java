package br.com.cobrai.dto;

import br.com.cobrai.validacao.Textos;
import br.com.cobrai.validacao.VencimentoValido;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public record CobrancaEntrada(
        @NotNull(message = "Escolha o cliente.")
        Long clienteId,

        @NotNull(message = "Informe a descrição.")
        @Size(max = 200, message = "A descrição deve ter até 200 caracteres.")
        @Pattern(regexp = Textos.SEM_CONTROLE, message = Textos.MSG_CONTROLE)
        String descricao,

        // Digits recusa a terceira casa: o PostgreSQL arredondaria em silêncio.
        @NotNull(message = "Informe o valor.")
        @DecimalMin(value = "0.01", message = "O valor deve ser maior que zero.")
        @DecimalMax(value = "9999999.99", message = "O valor máximo é R$ 9.999.999,99.")
        @Digits(integer = 7, fraction = 2, message = "Use no máximo 2 casas decimais.")
        BigDecimal valor,

        @NotNull(message = "Informe o vencimento.")
        @VencimentoValido
        LocalDate vencimento) {

    public CobrancaEntrada {
        descricao = Textos.limpar(descricao);
    }
}
