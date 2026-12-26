package br.com.cobrai.erro;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** Único lugar que monta o corpo de erro. Assim todos os erros têm o mesmo formato. */
@Component
public class RespostaDeErro {

    private final JsonMapper json;

    public RespostaDeErro(JsonMapper json) {
        this.json = json;
    }

    static ProblemDetail montar(CodigoErro codigo, Map<String, String> erros, String caminho) {
        ProblemDetail corpo = ProblemDetail.forStatusAndDetail(codigo.status(), codigo.detalhe());
        corpo.setType(URI.create("about:blank"));
        corpo.setTitle(codigo.titulo());
        corpo.setInstance(comoUri(caminho));
        corpo.setProperty("codigo", codigo.name());
        corpo.setProperty("erros", erros);
        return corpo;
    }

    /** Para filtros e segurança, que rodam antes dos controllers e não passam pelo TratadorDeErros. */
    public void escrever(HttpServletRequest requisicao, HttpServletResponse resposta, CodigoErro codigo)
            throws IOException {
        resposta.setStatus(codigo.status().value());
        resposta.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        byte[] corpo = json.writeValueAsBytes(montar(codigo, Map.of(), requisicao.getRequestURI()));
        resposta.setContentLength(corpo.length);
        resposta.getOutputStream().write(corpo);
    }

    /** O caminho vem do cliente e pode não ser uma URI válida; isso não pode gerar um segundo erro. */
    private static URI comoUri(String caminho) {
        try {
            return new URI(caminho);
        } catch (URISyntaxException e) {
            return URI.create("/");
        }
    }
}
