package br.com.cobrai.service;

import br.com.cobrai.dto.CobrancaResposta;
import br.com.cobrai.dto.PainelResposta;
import br.com.cobrai.repository.CobrancaRepository;
import br.com.cobrai.repository.TotaisDoPainel;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PainelService {

    private static final Limit PROXIMAS = Limit.of(5);

    private final CobrancaRepository cobrancas;
    private final Clock relogio;

    PainelService(CobrancaRepository cobrancas, Clock relogio) {
        this.cobrancas = cobrancas;
        this.relogio = relogio;
    }

    @Transactional(readOnly = true)
    public PainelResposta montar(Long usuarioId) {
        LocalDate hoje = LocalDate.now(relogio);
        YearMonth mes = YearMonth.from(hoje);
        TotaisDoPainel totais = cobrancas.somar(usuarioId, hoje, mes.atDay(1), mes.atEndOfMonth());
        List<CobrancaResposta> proximas = cobrancas.proximasEmAberto(usuarioId, PROXIMAS).stream()
                .map(cobranca -> CobrancaResposta.de(cobranca, hoje))
                .toList();
        return new PainelResposta(
                zeroSeNulo(totais.aReceber()),
                zeroSeNulo(totais.atrasado()),
                zeroSeNulo(totais.recebido()),
                proximas);
    }

    /** No SQL, a soma de nenhuma linha é nula, não zero. */
    private static BigDecimal zeroSeNulo(BigDecimal soma) {
        return soma == null ? new BigDecimal("0.00") : soma;
    }
}
