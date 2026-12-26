package br.com.cobrai.integracao;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

/** Com a configuração padrão, inventar um X-Forwarded-For novo a cada tentativa não escapa do limite. */
@TestPropertySource(properties = "server.forward-headers-strategy=none")
class IpNaoConfiavelIT extends BaseIT {

    @Test
    void cabecalhoInventadoNaoEscapaDoLimite() {
        String email = novoEmail();
        for (int i = 0; i < 5; i++) {
            assertThat(entrar(visitante(), email, "errada").status()).isEqualTo(401);
        }
        verificarErro(entrar(visitante(), email, "errada"), 429, "MUITAS_TENTATIVAS");
    }
}
