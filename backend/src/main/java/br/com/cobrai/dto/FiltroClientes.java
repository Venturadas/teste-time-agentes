package br.com.cobrai.dto;

import br.com.cobrai.validacao.Textos;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Parâmetros de GET /clientes. Os limites de página impedem que alguém peça a tabela inteira de uma vez. */
public record FiltroClientes(
        @Size(max = 100, message = "A busca deve ter até 100 caracteres.")
        @Pattern(regexp = Textos.SEM_CONTROLE, message = Textos.MSG_CONTROLE)
        String busca,

        @Min(value = 0, message = "A página deve ficar entre 0 e 100000.")
        @Max(value = 100_000, message = "A página deve ficar entre 0 e 100000.")
        Integer pagina,

        @Min(value = 1, message = "O tamanho deve ficar entre 1 e 100.")
        @Max(value = 100, message = "O tamanho deve ficar entre 1 e 100.")
        Integer tamanho) {

    public FiltroClientes {
        busca = Textos.limpar(busca);
        pagina = pagina == null ? 0 : pagina;
        tamanho = tamanho == null ? 20 : tamanho;
    }
}
