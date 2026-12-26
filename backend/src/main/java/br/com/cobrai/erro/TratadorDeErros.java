package br.com.cobrai.erro;

import br.com.cobrai.config.LimiteDeCorpoFilter.CorpoMuitoGrandeException;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import java.util.TreeMap;
import org.apache.tomcat.util.http.InvalidParameterException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Transforma qualquer exceção dos controllers na resposta de erro do contrato.
 * A classe-mãe já reconhece os erros do Spring MVC (rota, método, formato, tipo).
 */
@RestControllerAdvice
public class TratadorDeErros extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(TratadorDeErros.class);

    @ExceptionHandler
    ResponseEntity<Object> negocio(ErroDeNegocio erro, HttpServletRequest requisicao) {
        HttpHeaders cabecalhos = new HttpHeaders();
        if (erro.espera() != null) {
            // Arredonda para cima: avisar cedo demais faria o cliente receber outro 429.
            cabecalhos.set(HttpHeaders.RETRY_AFTER, String.valueOf(erro.espera().plusMillis(999).toSeconds()));
        }
        ResponseEntity<Object> resposta = responder(erro.codigo(), erro.erros(), cabecalhos, requisicao);
        ((ProblemDetail) resposta.getBody()).setDetail(erro.detalhe());
        return resposta;
    }

    /** O Tomcat não conseguiu ler os parâmetros da URL, como em busca=%ED%A0%80, que não é UTF-8. */
    @ExceptionHandler
    ResponseEntity<Object> parametroIlegivel(InvalidParameterException erro, HttpServletRequest requisicao) {
        return responder(CodigoErro.REQUISICAO_INVALIDA, Map.of(), new HttpHeaders(), requisicao);
    }

    /** O registro foi excluído por outra requisição entre a leitura e a gravação. */
    @ExceptionHandler
    ResponseEntity<Object> excluidoDuranteEdicao(ObjectOptimisticLockingFailureException erro,
            HttpServletRequest requisicao) {
        return responder(CodigoErro.NAO_ENCONTRADO, Map.of(), new HttpHeaders(), requisicao);
    }

    /** Falha não prevista: a causa vai para o log e o cliente recebe só uma mensagem genérica. */
    @ExceptionHandler(Exception.class)
    ResponseEntity<Object> inesperado(Exception erro, HttpServletRequest requisicao) {
        log.error("Falha inesperada em {} {}", requisicao.getMethod(), requisicao.getRequestURI(), erro);
        return responder(CodigoErro.ERRO_INTERNO, Map.of(), new HttpHeaders(), requisicao);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException erro,
            HttpHeaders cabecalhos, HttpStatusCode status, WebRequest requisicao) {
        Map<String, String> erros = new TreeMap<>();
        for (FieldError campo : erro.getBindingResult().getFieldErrors()) {
            // Falha de conversão (pagina=abc) traz texto técnico em inglês; não pode sair na resposta.
            String mensagem = campo.isBindingFailure() ? "Valor inválido." : campo.getDefaultMessage();
            // O contrato pede uma mensagem por campo; a primeira em ordem alfabética é sempre a mesma.
            erros.merge(campo.getField(), mensagem, (a, b) -> a.compareTo(b) <= 0 ? a : b);
        }
        return responder(CodigoErro.VALIDACAO, erros, cabecalhos, ((ServletWebRequest) requisicao).getRequest());
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException erro,
            HttpHeaders cabecalhos, HttpStatusCode status, WebRequest requisicao) {
        CodigoErro codigo = erro.contains(CorpoMuitoGrandeException.class)
                ? CodigoErro.CORPO_MUITO_GRANDE
                : CodigoErro.REQUISICAO_INVALIDA;
        return responder(codigo, Map.of(), cabecalhos, ((ServletWebRequest) requisicao).getRequest());
    }

    /** Todos os outros erros do Spring MVC passam por aqui. */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception erro, Object corpo, HttpHeaders cabecalhos,
            HttpStatusCode status, WebRequest requisicao) {
        if (status.is5xxServerError()) {
            log.error("Falha ao processar a requisição", erro);
        }
        return responder(CodigoErro.doStatus(status.value()), Map.of(), cabecalhos,
                ((ServletWebRequest) requisicao).getRequest());
    }

    private static ResponseEntity<Object> responder(CodigoErro codigo, Map<String, String> erros,
            HttpHeaders cabecalhos, HttpServletRequest requisicao) {
        return ResponseEntity.status(codigo.status())
                .headers(cabecalhos)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(RespostaDeErro.montar(codigo, erros, requisicao.getRequestURI()));
    }
}
