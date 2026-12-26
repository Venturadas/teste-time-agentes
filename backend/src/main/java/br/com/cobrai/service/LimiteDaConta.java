package br.com.cobrai.service;

import br.com.cobrai.erro.CodigoErro;
import br.com.cobrai.erro.ErroDeNegocio;
import br.com.cobrai.repository.ClienteRepository;
import br.com.cobrai.repository.CobrancaRepository;
import br.com.cobrai.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Autoriza cada criação de registro. O cadastro é aberto: sem estes limites, uma só conta encheria o
 * disco do banco de todos.
 * MANDATORY exige a transação de quem chama: a trava precisa durar até o registro novo ser gravado.
 */
@Service
@Transactional(propagation = Propagation.MANDATORY)
class LimiteDaConta {

    private static final int MAXIMO_CLIENTES = 2_000;
    private static final int MAXIMO_COBRANCAS = 20_000;

    private final UsuarioRepository usuarios;
    private final ClienteRepository clientes;
    private final CobrancaRepository cobrancas;
    private final LimiteDeTentativas ritmo;

    LimiteDaConta(UsuarioRepository usuarios, ClienteRepository clientes, CobrancaRepository cobrancas,
            LimiteDeTentativas ritmo) {
        this.usuarios = usuarios;
        this.clientes = clientes;
        this.cobrancas = cobrancas;
        this.ritmo = ritmo;
    }

    void autorizarCliente(Long usuarioId) {
        contarETravar(usuarioId);
        if (clientes.countByUsuarioId(usuarioId) >= MAXIMO_CLIENTES) {
            throw ErroDeNegocio.comDetalhe(CodigoErro.LIMITE_DA_CONTA,
                    "Sua conta chegou ao limite de 2.000 clientes. Exclua algum para criar outro.");
        }
    }

    void autorizarCobranca(Long usuarioId) {
        contarETravar(usuarioId);
        if (cobrancas.countByUsuarioId(usuarioId) >= MAXIMO_COBRANCAS) {
            throw ErroDeNegocio.comDetalhe(CodigoErro.LIMITE_DA_CONTA,
                    "Sua conta chegou ao limite de 20.000 cobranças. Exclua alguma para criar outra.");
        }
    }

    /**
     * Com a linha do usuário travada, a contagem feita em seguida continua certa até a gravação: duas
     * criações simultâneas não ocupam a mesma última vaga. A exclusão da conta usa a mesma trava.
     */
    private void contarETravar(Long usuarioId) {
        ritmo.contarCriacao(usuarioId);
        if (usuarios.travar(usuarioId).isEmpty()) {
            throw ErroDeNegocio.de(CodigoErro.NAO_AUTENTICADO);
        }
    }
}
