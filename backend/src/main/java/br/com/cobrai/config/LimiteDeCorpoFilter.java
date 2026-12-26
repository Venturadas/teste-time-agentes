package br.com.cobrai.config;

import br.com.cobrai.erro.CodigoErro;
import br.com.cobrai.erro.RespostaDeErro;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Recusa corpos grandes antes de carregá-los na memória. O maior corpo válido da API tem menos de 3 KB. */
@Component
public class LimiteDeCorpoFilter extends OncePerRequestFilter {

    static final int MAXIMO_BYTES = 16 * 1024;

    private final RespostaDeErro respostaDeErro;

    LimiteDeCorpoFilter(RespostaDeErro respostaDeErro) {
        this.respostaDeErro = respostaDeErro;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest requisicao, HttpServletResponse resposta, FilterChain cadeia)
            throws ServletException, IOException {
        if (requisicao.getContentLengthLong() > MAXIMO_BYTES) {
            respostaDeErro.escrever(requisicao, resposta, CodigoErro.CORPO_MUITO_GRANDE);
            return;
        }
        // O tamanho pode não vir declarado (envio em blocos); por isso também contamos durante a leitura.
        cadeia.doFilter(new RequisicaoLimitada(requisicao), resposta);
    }

    /** Chega ao TratadorDeErros como causa do erro de leitura do JSON. */
    public static class CorpoMuitoGrandeException extends IOException {
    }

    private static class RequisicaoLimitada extends HttpServletRequestWrapper {

        RequisicaoLimitada(HttpServletRequest requisicao) {
            super(requisicao);
        }

        @Override
        public ServletInputStream getInputStream() throws IOException {
            return new EntradaLimitada(super.getInputStream());
        }
    }

    private static class EntradaLimitada extends ServletInputStream {

        private final ServletInputStream original;
        private int lidos;

        EntradaLimitada(ServletInputStream original) {
            this.original = original;
        }

        @Override
        public int read() throws IOException {
            int lido = original.read();
            contar(lido < 0 ? 0 : 1);
            return lido;
        }

        @Override
        public int read(byte[] destino, int inicio, int tamanho) throws IOException {
            int quantidade = original.read(destino, inicio, tamanho);
            contar(Math.max(quantidade, 0));
            return quantidade;
        }

        private void contar(int quantidade) throws CorpoMuitoGrandeException {
            lidos += quantidade;
            if (lidos > MAXIMO_BYTES) {
                throw new CorpoMuitoGrandeException();
            }
        }

        @Override
        public boolean isFinished() {
            return original.isFinished();
        }

        @Override
        public boolean isReady() {
            return original.isReady();
        }

        @Override
        public void setReadListener(ReadListener ouvinte) {
            original.setReadListener(ouvinte);
        }
    }
}
