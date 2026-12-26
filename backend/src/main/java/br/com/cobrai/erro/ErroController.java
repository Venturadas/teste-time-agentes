package br.com.cobrai.erro;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Última rede: erros que acontecem fora dos controllers (URL recusada pelo firewall do Spring Security,
 * banco fora do ar dentro de um filtro) chegam em /error. Substitui a página padrão do Spring Boot.
 */
@RestController
public class ErroController implements ErrorController {

    @RequestMapping("/error")
    ResponseEntity<ProblemDetail> erro(HttpServletRequest requisicao) {
        // Sem status, alguém abriu /error diretamente: para quem está de fora, a página não existe.
        Integer status = (Integer) requisicao.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        String caminho = (String) requisicao.getAttribute(RequestDispatcher.ERROR_REQUEST_URI);
        CodigoErro codigo = CodigoErro.doStatus(status == null ? 404 : status);
        return ResponseEntity.status(codigo.status())
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(RespostaDeErro.montar(codigo, Map.of(), caminho == null ? "/error" : caminho));
    }
}
