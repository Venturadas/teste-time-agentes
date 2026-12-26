package br.com.cobrai.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import br.com.cobrai.erro.ErroDeNegocio;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class LimiteDeTentativasTest {

    private final RelogioManual relogio = new RelogioManual();
    private final LimiteDeTentativas limite = new LimiteDeTentativas(relogio);

    @Test
    void sextaFalhaDoMesmoEmailEIpEsperaOFimDaJanela() {
        repetir(5, () -> limite.contarSenha("ana@x.com", "1.1.1.1"));
        relogio.avancar(Duration.ofMinutes(10));

        assertThatExceptionOfType(ErroDeNegocio.class)
                .isThrownBy(() -> limite.contarSenha("ana@x.com", "1.1.1.1"))
                .satisfies(erro -> assertThat(erro.espera()).isEqualTo(Duration.ofMinutes(5)));
        assertThatCode(() -> limite.contarSenha("ana@x.com", "2.2.2.2")).doesNotThrowAnyException();

        relogio.avancar(Duration.ofMinutes(5));
        assertThatCode(() -> limite.contarSenha("ana@x.com", "1.1.1.1")).doesNotThrowAnyException();
    }

    @Test
    void vinteFalhasBloqueiamOIpParaQualquerEmail() {
        for (int i = 0; i < 20; i++) {
            limite.contarSenha("pessoa" + i + "@x.com", "1.1.1.1");
        }
        assertThatExceptionOfType(ErroDeNegocio.class)
                .isThrownBy(() -> limite.contarSenha("outra@x.com", "1.1.1.1"));
    }

    @Test
    void senhaCertaZeraOParEmailIpMasNaoAsFalhasDoIp() {
        repetir(4, () -> limite.contarSenha("ana@x.com", "1.1.1.1"));
        limite.contarSenha("ana@x.com", "1.1.1.1");
        limite.senhaCerta("ana@x.com", "1.1.1.1");
        repetir(5, () -> limite.contarSenha("ana@x.com", "1.1.1.1"));
        // 4 + 5 falhas até aqui: restam 11 das 20 do IP.
        for (int i = 0; i < 11; i++) {
            limite.contarSenha("pessoa" + i + "@x.com", "1.1.1.1");
        }
        assertThatExceptionOfType(ErroDeNegocio.class)
                .isThrownBy(() -> limite.contarSenha("outra@x.com", "1.1.1.1"));
    }

    @Test
    void decimoPrimeiroCadastroDoIpEsperaUmaHora() {
        repetir(10, () -> limite.contarCadastro("1.1.1.1"));
        assertThatExceptionOfType(ErroDeNegocio.class).isThrownBy(() -> limite.contarCadastro("1.1.1.1"));
        relogio.avancar(Duration.ofHours(1));
        assertThatCode(() -> limite.contarCadastro("1.1.1.1")).doesNotThrowAnyException();
    }

    @Test
    void enderecosDoMesmoBlocoIpv6ContamJuntos() {
        assertThat(LimiteDeTentativas.origem("2001:db8:1:2::1"))
                .isEqualTo(LimiteDeTentativas.origem("2001:db8:1:2:ffff:ffff:ffff:ffff"))
                .isNotEqualTo(LimiteDeTentativas.origem("2001:db8:1:3::1"));
    }

    @Test
    void sessentaEUmaCriacoesNoMesmoMinutoSaoBarradasSoNaquelaConta() {
        repetir(60, () -> limite.contarCriacao(1L));
        assertThatExceptionOfType(ErroDeNegocio.class).isThrownBy(() -> limite.contarCriacao(1L));
        assertThatCode(() -> limite.contarCriacao(2L)).doesNotThrowAnyException();
        relogio.avancar(Duration.ofMinutes(1));
        assertThatCode(() -> limite.contarCriacao(1L)).doesNotThrowAnyException();
    }

    @Test
    void ipNoLogNaoPermiteForjarLinhaNemCampo() {
        assertThat(LimiteDeTentativas.ipParaLog("1.1.1.1\r\nConta excluída: conta=9"))
                .startsWith("1.1.1.1__").doesNotContain("\r", "\n", " ", "=").hasSizeLessThanOrEqualTo(45);
        assertThat(LimiteDeTentativas.ipParaLog("2001:db8::1")).isEqualTo("2001:db8::1");
    }

    @Test
    void contadorNaoPassaDaCapacidadeELimpaOsVencidos() {
        ContadorPorJanela contador = new ContadorPorJanela(1, Duration.ofMinutes(1), 3, relogio);
        for (int i = 0; i < 10; i++) {
            contador.somar("chave" + i);
        }
        assertThat(contador.tamanho()).isEqualTo(3);

        relogio.avancar(Duration.ofMinutes(1));
        contador.somar("nova");
        assertThat(contador.tamanho()).isEqualTo(1);
    }

    private static void repetir(int vezes, Runnable acao) {
        for (int i = 0; i < vezes; i++) {
            acao.run();
        }
    }

    /** Permite testar a passagem do tempo sem esperar de verdade. */
    private static class RelogioManual extends Clock {

        private Instant agora = Instant.parse("2026-12-20T12:00:00Z");

        void avancar(Duration duracao) {
            agora = agora.plus(duracao);
        }

        @Override
        public Instant instant() {
            return agora;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId fuso) {
            throw new UnsupportedOperationException();
        }
    }
}
