package br.com.cobrai.repository;

import java.math.BigDecimal;

/** Somas calculadas pelo banco. Cada uma é nula quando não há cobrança para somar. */
public record TotaisDoPainel(BigDecimal aReceber, BigDecimal atrasado, BigDecimal recebido) {
}
