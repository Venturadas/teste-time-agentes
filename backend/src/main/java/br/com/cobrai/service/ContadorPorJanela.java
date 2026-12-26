package br.com.cobrai.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Conta ocorrências por chave dentro de uma janela que começa na primeira ocorrência.
 * Fica em memória porque há um só processo; com vários, seria preciso um lugar comum (banco ou Redis).
 */
class ContadorPorJanela {

    private static final class Janela {
        private final Instant fim;
        private int total;
        private boolean avisada;

        private Janela(Instant fim) {
            this.fim = fim;
        }
    }

    private final int maximo;
    private final Duration duracao;
    private final int capacidade;
    private final Clock relogio;

    /** Mantém a ordem de criação. Como todas duram o mesmo, as primeiras são sempre as que vencem antes. */
    private final Map<String, Janela> janelas = new LinkedHashMap<>();

    ContadorPorJanela(int maximo, Duration duracao, int capacidade, Clock relogio) {
        this.maximo = maximo;
        this.duracao = duracao;
        this.capacidade = capacidade;
        this.relogio = relogio;
    }

    /** Tempo que falta para liberar a chave; zero se ela não está bloqueada. */
    synchronized Duration espera(String chave) {
        removerVencidas();
        Janela janela = janelas.get(chave);
        return janela == null || janela.total < maximo
                ? Duration.ZERO
                : Duration.between(relogio.instant(), janela.fim);
    }

    synchronized void somar(String chave) {
        removerVencidas();
        Janela janela = janelas.get(chave);
        if (janela == null) {
            // Cheio: descarta a mais antiga. Sem teto, um ataque com muitos IPs esgotaria a memória.
            if (janelas.size() >= capacidade) {
                janelas.remove(janelas.keySet().iterator().next());
            }
            janela = new Janela(relogio.instant().plus(duracao));
            janelas.put(chave, janela);
        }
        janela.total++;
    }

    synchronized void devolver(String chave) {
        Janela janela = janelas.get(chave);
        if (janela != null && --janela.total <= 0) {
            janelas.remove(chave);
        }
    }

    synchronized void zerar(String chave) {
        janelas.remove(chave);
    }

    /** Verdadeiro só no primeiro bloqueio da janela: um ataque não pode encher o disco com linhas de log. */
    synchronized boolean primeiroBloqueio(String chave) {
        Janela janela = janelas.get(chave);
        if (janela == null || janela.total < maximo || janela.avisada) {
            return false;
        }
        janela.avisada = true;
        return true;
    }

    synchronized int tamanho() {
        return janelas.size();
    }

    /** Limpeza a cada uso, a partir das mais antigas: dispensa uma tarefa agendada. */
    private void removerVencidas() {
        Instant agora = relogio.instant();
        Iterator<Janela> iterador = janelas.values().iterator();
        while (iterador.hasNext() && !iterador.next().fim.isAfter(agora)) {
            iterador.remove();
        }
    }
}
