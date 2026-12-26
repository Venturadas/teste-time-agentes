package br.com.cobrai.dto;

import br.com.cobrai.model.Cliente;
import br.com.cobrai.model.Cobranca;
import br.com.cobrai.model.Situacao;
import java.math.BigDecimal;
import java.time.LocalDate;

public record CobrancaResposta(
        Long id,
        ClienteDaCobranca cliente,
        String descricao,
        BigDecimal valor,
        LocalDate vencimento,
        Situacao situacao,
        LocalDate dataPagamento) {

    /** Só o necessário para mostrar a cobrança e montar o lembrete do WhatsApp. */
    public record ClienteDaCobranca(Long id, String nome, String telefone) {
    }

    public static CobrancaResposta de(Cobranca cobranca, LocalDate hoje) {
        Cliente cliente = cobranca.getCliente();
        return new CobrancaResposta(
                cobranca.getId(),
                new ClienteDaCobranca(cliente.getId(), cliente.getNome(), cliente.getTelefone()),
                cobranca.getDescricao(),
                cobranca.getValor(),
                cobranca.getVencimento(),
                Situacao.de(cobranca.getVencimento(), cobranca.getDataPagamento(), hoje),
                cobranca.getDataPagamento());
    }
}
