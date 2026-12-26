package br.com.cobrai.integracao;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

/** Os eventos de segurança precisam aparecer no log sem levar dados pessoais junto. */
@ExtendWith(OutputCaptureExtension.class)
class LogDeSegurancaIT extends BaseIT {

    @Test
    void registraFalhaBloqueioEExclusaoSemSenhaNemEmail(CapturedOutput log) {
        String email = novoEmail();
        Navegador ana = visitante();
        long conta = cadastrar(ana, email).id();
        Navegador atacante = visitante().comIp("198.19.0.3");
        entrar(atacante, "ninguem@exemplo.com", "senha-secreta-errada");
        for (int i = 0; i < 8; i++) {
            entrar(atacante, email, "senha-secreta-errada");
        }
        ana.post("/api/v1/contas/eu/exclusao", "{\"senha\": \"" + SENHA + "\"}");

        assertThat(log.getOut())
                .contains("Senha recusada: conta=inexistente ip=198.19.0.3")
                .contains("Senha recusada: conta=" + conta + " ip=198.19.0.3")
                .containsOnlyOnce("Tentativas de senha bloqueadas: ip=198.19.0.3")
                .contains("Conta excluída: conta=" + conta + " ip=")
                .doesNotContain(email, "ninguem@exemplo.com", "senha-secreta-errada", SENHA);
    }
}
