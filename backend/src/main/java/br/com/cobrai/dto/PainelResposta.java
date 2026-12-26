package br.com.cobrai.dto;

import java.math.BigDecimal;
import java.util.List;

public record PainelResposta(
        BigDecimal totalAReceber,
        BigDecimal totalAtrasado,
        BigDecimal recebidoNoMes,
        List<CobrancaResposta> proximasCobrancas) {
}
