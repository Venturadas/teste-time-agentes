package br.com.cobrai.service;

import br.com.cobrai.dto.ContaEntrada;
import br.com.cobrai.dto.ContaResposta;
import br.com.cobrai.dto.LoginEntrada;
import br.com.cobrai.erro.CodigoErro;
import br.com.cobrai.erro.ErroDeNegocio;
import br.com.cobrai.model.Usuario;
import br.com.cobrai.repository.ClienteRepository;
import br.com.cobrai.repository.CobrancaRepository;
import br.com.cobrai.repository.UsuarioRepository;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Camada service: regras de negócio, permissão sobre os dados e transações.
 * Aqui não há @Transactional na classe: o BCrypt demora, e uma transação aberta seguraria uma conexão
 * do banco esse tempo todo. Cada acesso usa a própria transação curta.
 */
@Service
public class ContaService {

    private static final Logger log = LoggerFactory.getLogger(ContaService.class);

    private final UsuarioRepository usuarios;
    private final ClienteRepository clientes;
    private final CobrancaRepository cobrancas;
    private final PasswordEncoder codificador;
    private final LimiteDeTentativas limite;
    private final TransactionTemplate transacao;
    private final String hashDeNinguem;

    ContaService(UsuarioRepository usuarios, ClienteRepository clientes, CobrancaRepository cobrancas,
            PasswordEncoder codificador, LimiteDeTentativas limite, TransactionTemplate transacao) {
        this.usuarios = usuarios;
        this.clientes = clientes;
        this.cobrancas = cobrancas;
        this.codificador = codificador;
        this.limite = limite;
        this.transacao = transacao;
        this.hashDeNinguem = codificador.encode(UUID.randomUUID().toString());
    }

    public ContaResposta cadastrar(ContaEntrada entrada, String ip) {
        limite.contarCadastro(ip);
        if (usuarios.existsByEmail(entrada.email())) {
            throw emailJaCadastrado();
        }
        Usuario usuario = new Usuario(entrada.nome(), entrada.email(), codificador.encode(entrada.senha()));
        try {
            return ContaResposta.de(usuarios.saveAndFlush(usuario));
        } catch (DataIntegrityViolationException e) {
            // Dois cadastros simultâneos passam pela consulta acima; a restrição única do banco decide.
            // Outra violação seria defeito nosso e segue como erro interno.
            if (usuarios.existsByEmail(entrada.email())) {
                throw emailJaCadastrado();
            }
            throw e;
        }
    }

    public ContaResposta entrar(LoginEntrada entrada, String ip) {
        Usuario usuario = conferirSenha(entrada.email(), entrada.senha(), ip);
        if (usuario == null) {
            throw ErroDeNegocio.de(CodigoErro.CREDENCIAIS_INVALIDAS);
        }
        return ContaResposta.de(usuario);
    }

    public ContaResposta buscar(Long id) {
        return ContaResposta.de(obter(id));
    }

    public void excluir(Long id, String senha, String ip) {
        if (conferirSenha(obter(id).getEmail(), senha, ip) == null) {
            throw ErroDeNegocio.noCampo(CodigoErro.SENHA_INCORRETA, "senha", "Senha incorreta.");
        }
        // Tudo ou nada, dos dependentes para o dono, como exigem as chaves estrangeiras.
        transacao.executeWithoutResult(status -> {
            // Espera as criações em andamento e segura as próximas. Sem a trava, uma cobrança criada no
            // meio da exclusão faria a chave estrangeira recusar tudo.
            if (usuarios.travar(id).isEmpty()) {
                throw ErroDeNegocio.de(CodigoErro.NAO_AUTENTICADO);
            }
            cobrancas.excluirTodasDoUsuario(id);
            clientes.excluirTodosDoUsuario(id);
            usuarios.excluir(id);
        });
        log.info("Conta excluída: conta={} ip={}", id, LimiteDeTentativas.ipParaLog(ip));
    }

    /** Devolve o usuário se a senha estiver certa ou null se não estiver, já contando a tentativa. */
    private Usuario conferirSenha(String email, String senha, String ip) {
        limite.contarSenha(email, ip);
        Usuario usuario;
        boolean certa;
        try {
            usuario = usuarios.findByEmail(email).orElse(null);
            // Sem usuário, compara com um hash qualquer para gastar o mesmo tempo. Uma resposta mais
            // rápida revelaria quais e-mails têm conta.
            certa = codificador.matches(senha, usuario == null ? hashDeNinguem : usuario.getSenhaHash());
        } catch (RuntimeException e) {
            limite.devolverSenha(email, ip);
            throw e;
        }
        // O BCrypt só olha 72 bytes: uma senha maior com o mesmo começo pareceria certa.
        boolean cabeNoBcrypt = senha.getBytes(StandardCharsets.UTF_8).length <= 72;
        if (usuario == null || !certa || !cabeNoBcrypt) {
            // Nem senha nem e-mail: às vezes a pessoa digita a senha no campo do e-mail.
            log.warn("Senha recusada: conta={} ip={}", usuario == null ? "inexistente" : usuario.getId(),
                    LimiteDeTentativas.ipParaLog(ip));
            return null;
        }
        limite.senhaCerta(email, ip);
        return usuario;
    }

    private Usuario obter(Long id) {
        return usuarios.findById(id).orElseThrow(() -> ErroDeNegocio.de(CodigoErro.NAO_AUTENTICADO));
    }

    private static ErroDeNegocio emailJaCadastrado() {
        return ErroDeNegocio.noCampo(CodigoErro.EMAIL_JA_CADASTRADO, "email", "Este e-mail já tem uma conta.");
    }
}
