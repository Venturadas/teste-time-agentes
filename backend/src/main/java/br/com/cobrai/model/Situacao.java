package br.com.cobrai.model;

import java.time.LocalDate;

/** Situação de uma cobrança. É sempre calculada: gravada, ficaria errada na virada do dia. */
public enum Situacao {
    PAGA, ATRASADA, PENDENTE;

    public static Situacao de(LocalDate vencimento, LocalDate dataPagamento, LocalDate hoje) {
        if (dataPagamento != null) {
            return PAGA;
        }
        // Vencer hoje ainda não é atraso: o cliente tem o dia inteiro para pagar.
        return vencimento.isBefore(hoje) ? ATRASADA : PENDENTE;
    }
}
