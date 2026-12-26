package br.com.cobrai.dto;

import br.com.cobrai.model.Situacao;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/** Parâmetros de GET /cobrancas. Situação nula significa todas. */
public record FiltroCobrancas(
        Situacao situacao,

        @Min(value = 0, message = "A página deve ficar entre 0 e 100000.")
        @Max(value = 100_000, message = "A página deve ficar entre 0 e 100000.")
        Integer pagina,

        @Min(value = 1, message = "O tamanho deve ficar entre 1 e 100.")
        @Max(value = 100, message = "O tamanho deve ficar entre 1 e 100.")
        Integer tamanho) {

    public FiltroCobrancas {
        pagina = pagina == null ? 0 : pagina;
        tamanho = tamanho == null ? 20 : tamanho;
    }
}
