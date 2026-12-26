package br.com.cobrai.erro;

import java.time.Duration;
import java.util.Map;

/** Erro esperado, lançado pelos services. O TratadorDeErros o transforma na resposta HTTP. */
public class ErroDeNegocio extends RuntimeException {

    private final CodigoErro codigo;
    private final String detalhe;
    private final Map<String, String> erros;
    private final Duration espera;

    private ErroDeNegocio(CodigoErro codigo, String detalhe, Map<String, String> erros, Duration espera) {
        super(codigo.name());
        this.codigo = codigo;
        this.detalhe = detalhe;
        this.erros = erros;
        this.espera = espera;
    }

    public static ErroDeNegocio de(CodigoErro codigo) {
        return comDetalhe(codigo, codigo.detalhe());
    }

    public static ErroDeNegocio noCampo(CodigoErro codigo, String campo, String mensagem) {
        return new ErroDeNegocio(codigo, codigo.detalhe(), Map.of(campo, mensagem), null);
    }

    public static ErroDeNegocio muitasTentativas(Duration espera) {
        CodigoErro codigo = CodigoErro.MUITAS_TENTATIVAS;
        return new ErroDeNegocio(codigo, codigo.detalhe(), Map.of(), espera);
    }

    /** Para quando o texto padrão do código não explica o suficiente. */
    public static ErroDeNegocio comDetalhe(CodigoErro codigo, String detalhe) {
        return new ErroDeNegocio(codigo, detalhe, Map.of(), null);
    }

    public CodigoErro codigo() {
        return codigo;
    }

    /** Texto em português que pode ser mostrado ao usuário. */
    public String detalhe() {
        return detalhe;
    }

    public Map<String, String> erros() {
        return erros;
    }

    /** Tempo até poder tentar de novo; nulo quando não se aplica. */
    public Duration espera() {
        return espera;
    }
}
