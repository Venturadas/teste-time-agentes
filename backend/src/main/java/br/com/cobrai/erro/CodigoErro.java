package br.com.cobrai.erro;

import org.springframework.http.HttpStatus;

/** Todos os erros que a API pode devolver, iguais à tabela da seção 4 do contrato. */
public enum CodigoErro {

    VALIDACAO(HttpStatus.BAD_REQUEST, "Dados inválidos", "Confira os campos destacados."),
    REQUISICAO_INVALIDA(HttpStatus.BAD_REQUEST, "Requisição inválida", "Não foi possível entender os dados enviados."),
    SENHA_INCORRETA(HttpStatus.BAD_REQUEST, "Senha incorreta", "A senha informada está incorreta."),
    NAO_AUTENTICADO(HttpStatus.UNAUTHORIZED, "Não autenticado", "Entre na sua conta para continuar."),
    CREDENCIAIS_INVALIDAS(HttpStatus.UNAUTHORIZED, "Credenciais inválidas", "E-mail ou senha incorretos."),
    CSRF_INVALIDO(HttpStatus.FORBIDDEN, "Requisição não autorizada", "Atualize a página e tente novamente."),
    NAO_ENCONTRADO(HttpStatus.NOT_FOUND, "Não encontrado", "O registro não existe ou foi excluído."),
    METODO_NAO_PERMITIDO(HttpStatus.METHOD_NOT_ALLOWED, "Método não permitido", "Esta operação não é aceita neste endereço."),
    EMAIL_JA_CADASTRADO(HttpStatus.CONFLICT, "E-mail já cadastrado", "Já existe uma conta com este e-mail."),
    CLIENTE_COM_COBRANCAS(HttpStatus.CONFLICT, "Cliente com cobranças", "Exclua as cobranças deste cliente antes de excluí-lo."),
    LIMITE_DA_CONTA(HttpStatus.CONFLICT, "Limite da conta", "Sua conta chegou ao limite de registros."),
    CORPO_MUITO_GRANDE(HttpStatus.CONTENT_TOO_LARGE, "Dados grandes demais", "Os dados enviados passam do tamanho permitido."),
    FORMATO_NAO_SUPORTADO(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Formato não suportado", "Envie os dados em JSON."),
    MUITAS_TENTATIVAS(HttpStatus.TOO_MANY_REQUESTS, "Muitas tentativas", "Muitas tentativas. Aguarde um pouco e tente novamente."),
    ERRO_INTERNO(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno", "Algo deu errado. Tente novamente em instantes.");

    private final HttpStatus status;
    private final String titulo;
    private final String detalhe;

    CodigoErro(HttpStatus status, String titulo, String detalhe) {
        this.status = status;
        this.titulo = titulo;
        this.detalhe = detalhe;
    }

    /** Traduz um status decidido pelo Spring ou pelo Tomcat para um código do contrato. */
    static CodigoErro doStatus(int status) {
        return switch (status) {
            case 401 -> NAO_AUTENTICADO;
            case 404 -> NAO_ENCONTRADO;
            case 405 -> METODO_NAO_PERMITIDO;
            case 413 -> CORPO_MUITO_GRANDE;
            case 415 -> FORMATO_NAO_SUPORTADO;
            default -> status >= 400 && status < 500 ? REQUISICAO_INVALIDA : ERRO_INTERNO;
        };
    }

    public HttpStatus status() {
        return status;
    }

    public String titulo() {
        return titulo;
    }

    public String detalhe() {
        return detalhe;
    }
}
