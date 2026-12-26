package br.com.cobrai.service;

import br.com.cobrai.erro.ErroDeNegocio;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Clock;
import java.time.Duration;
import java.util.Arrays;
import java.util.HexFormat;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Freia quem tenta adivinhar senhas, criar contas ou criar registros em massa (seção 5 do contrato).
 * A tentativa é contada antes de conferir a senha e devolvida se der certo. Contar só depois deixaria
 * passar centenas de requisições simultâneas antes da primeira falha ser registrada.
 */
@Service
public class LimiteDeTentativas {

    private static final Logger log = LoggerFactory.getLogger(LimiteDeTentativas.class);
    private static final Duration JANELA_SENHA = Duration.ofMinutes(15);
    private static final Duration JANELA_CADASTRO = Duration.ofHours(1);
    private static final Duration JANELA_CRIACAO = Duration.ofMinutes(1);
    private static final int CAPACIDADE = 20_000;

    private final ContadorPorJanela senhaPorEmailEIp;
    private final ContadorPorJanela senhaPorIp;
    private final ContadorPorJanela cadastroPorIp;
    private final ContadorPorJanela criacaoPorConta;

    LimiteDeTentativas(Clock relogio) {
        senhaPorEmailEIp = new ContadorPorJanela(5, JANELA_SENHA, CAPACIDADE, relogio);
        senhaPorIp = new ContadorPorJanela(20, JANELA_SENHA, CAPACIDADE, relogio);
        cadastroPorIp = new ContadorPorJanela(10, JANELA_CADASTRO, CAPACIDADE, relogio);
        criacaoPorConta = new ContadorPorJanela(60, JANELA_CRIACAO, CAPACIDADE, relogio);
    }

    /** synchronized: conferir e contar precisam acontecer juntos, sem outra requisição no meio. */
    synchronized void contarSenha(String email, String ip) {
        String origem = origem(ip);
        Duration esperaDoPar = senhaPorEmailEIp.espera(par(email, origem));
        Duration esperaDoIp = senhaPorIp.espera(origem);
        Duration espera = esperaDoPar.compareTo(esperaDoIp) > 0 ? esperaDoPar : esperaDoIp;
        if (espera.isPositive()) {
            // Os dois são consultados para marcar o aviso em ambos; "|" não para no primeiro verdadeiro.
            if (senhaPorEmailEIp.primeiroBloqueio(par(email, origem)) | senhaPorIp.primeiroBloqueio(origem)) {
                log.warn("Tentativas de senha bloqueadas: ip={}", ipParaLog(ip));
            }
            throw ErroDeNegocio.muitasTentativas(espera);
        }
        senhaPorEmailEIp.somar(par(email, origem));
        senhaPorIp.somar(origem);
    }

    /** Senha certa: zera o par e-mail + IP. No contador do IP só devolve esta tentativa. */
    synchronized void senhaCerta(String email, String ip) {
        String origem = origem(ip);
        senhaPorEmailEIp.zerar(par(email, origem));
        senhaPorIp.devolver(origem);
    }

    /** Falha nossa, como banco fora do ar: não conta contra a pessoa. */
    synchronized void devolverSenha(String email, String ip) {
        String origem = origem(ip);
        senhaPorEmailEIp.devolver(par(email, origem));
        senhaPorIp.devolver(origem);
    }

    synchronized void contarCadastro(String ip) {
        String origem = origem(ip);
        Duration espera = cadastroPorIp.espera(origem);
        if (espera.isPositive()) {
            if (cadastroPorIp.primeiroBloqueio(origem)) {
                log.warn("Cadastros bloqueados: ip={}", ipParaLog(ip));
            }
            throw ErroDeNegocio.muitasTentativas(espera);
        }
        cadastroPorIp.somar(origem);
    }

    /** Clientes e cobranças somam no mesmo contador. */
    synchronized void contarCriacao(Long usuarioId) {
        String conta = usuarioId.toString();
        Duration espera = criacaoPorConta.espera(conta);
        if (espera.isPositive()) {
            if (criacaoPorConta.primeiroBloqueio(conta)) {
                log.warn("Criações bloqueadas: conta={}", conta);
            }
            throw ErroDeNegocio.muitasTentativas(espera);
        }
        criacaoPorConta.somar(conta);
    }

    /**
     * Atrás de um proxy, o IP vem de um cabeçalho. Só passam caracteres de endereço, para ninguém forjar
     * uma linha ou um campo no log.
     */
    static String ipParaLog(String ip) {
        String limpo = ip.replaceAll("[^0-9A-Fa-f:.]", "_");
        return limpo.substring(0, Math.min(limpo.length(), 45));
    }

    private static String par(String email, String origem) {
        return origem + ' ' + email;
    }

    /**
     * Em IPv6 uma única casa recebe um bloco /64, com trilhões de endereços. Contar por endereço não
     * limitaria nada, então usamos só a primeira metade, que identifica o bloco.
     */
    static String origem(String ip) {
        if (!ip.contains(":")) {
            return ip;
        }
        try {
            // Com ":" o Java nunca consulta DNS: ou é um IPv6 válido ou dá erro.
            byte[] endereco = InetAddress.getByName(ip).getAddress();
            return endereco.length == 16
                    ? HexFormat.of().formatHex(Arrays.copyOf(endereco, 8))
                    : InetAddress.getByAddress(endereco).getHostAddress();
        } catch (UnknownHostException e) {
            return ip;
        }
    }
}
