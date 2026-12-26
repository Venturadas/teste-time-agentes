package br.com.cobrai.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class SituacaoTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 12, 20);

    @Test
    void vencimentoOntemEstaAtrasada() {
        assertThat(Situacao.de(HOJE.minusDays(1), null, HOJE)).isEqualTo(Situacao.ATRASADA);
    }

    @Test
    void vencimentoHojeAindaEstaPendente() {
        assertThat(Situacao.de(HOJE, null, HOJE)).isEqualTo(Situacao.PENDENTE);
    }

    @Test
    void vencimentoFuturoEstaPendente() {
        assertThat(Situacao.de(HOJE.plusDays(1), null, HOJE)).isEqualTo(Situacao.PENDENTE);
    }

    @Test
    void comPagamentoEstaPagaMesmoVencida() {
        assertThat(Situacao.de(HOJE.minusDays(30), HOJE, HOJE)).isEqualTo(Situacao.PAGA);
    }
}
