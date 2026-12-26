package br.com.cobrai.service;

import br.com.cobrai.dto.CobrancaEntrada;
import br.com.cobrai.dto.CobrancaResposta;
import br.com.cobrai.dto.FiltroCobrancas;
import br.com.cobrai.dto.PaginaResposta;
import br.com.cobrai.erro.CodigoErro;
import br.com.cobrai.erro.ErroDeNegocio;
import br.com.cobrai.model.Cliente;
import br.com.cobrai.model.Cobranca;
import br.com.cobrai.repository.ClienteRepository;
import br.com.cobrai.repository.CobrancaRepository;
import java.time.Clock;
import java.time.LocalDate;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class CobrancaService {

    private final CobrancaRepository cobrancas;
    private final ClienteRepository clientes;
    private final LimiteDaConta limite;
    private final Clock relogio;

    CobrancaService(CobrancaRepository cobrancas, ClienteRepository clientes, LimiteDaConta limite, Clock relogio) {
        this.cobrancas = cobrancas;
        this.clientes = clientes;
        this.limite = limite;
        this.relogio = relogio;
    }

    @Transactional(readOnly = true)
    public PaginaResposta<CobrancaResposta> listar(Long usuarioId, FiltroCobrancas filtro) {
        LocalDate hoje = LocalDate.now(relogio);
        PageRequest pagina = PageRequest.of(filtro.pagina(), filtro.tamanho());
        Page<Cobranca> encontradas = switch (filtro.situacao()) {
            case null -> cobrancas.todas(usuarioId, pagina);
            case PAGA -> cobrancas.pagas(usuarioId, pagina);
            case ATRASADA -> cobrancas.atrasadas(usuarioId, hoje, pagina);
            case PENDENTE -> cobrancas.pendentes(usuarioId, hoje, pagina);
        };
        return PaginaResposta.de(encontradas, cobranca -> CobrancaResposta.de(cobranca, hoje));
    }

    @Transactional(readOnly = true)
    public CobrancaResposta buscar(Long usuarioId, Long id) {
        return responder(obter(usuarioId, id));
    }

    public CobrancaResposta criar(Long usuarioId, CobrancaEntrada entrada) {
        limite.autorizarCobranca(usuarioId);
        Cliente cliente = obterCliente(usuarioId, entrada.clienteId());
        return gravar(new Cobranca(usuarioId, cliente, entrada.descricao(), entrada.valor(), entrada.vencimento()));
    }

    public CobrancaResposta editar(Long usuarioId, Long id, CobrancaEntrada entrada) {
        Cobranca cobranca = obter(usuarioId, id);
        Cliente cliente = obterCliente(usuarioId, entrada.clienteId());
        cobranca.alterar(cliente, entrada.descricao(), entrada.valor(), entrada.vencimento());
        return gravar(cobranca);
    }

    public void excluir(Long usuarioId, Long id) {
        if (cobrancas.excluir(id, usuarioId) == 0) {
            throw naoEncontrada();
        }
    }

    /** Repetir não muda nada: a data do primeiro pagamento é mantida. */
    public CobrancaResposta marcarPaga(Long usuarioId, Long id) {
        cobrancas.marcarPaga(id, usuarioId, LocalDate.now(relogio));
        return responder(obter(usuarioId, id));
    }

    public CobrancaResposta reabrir(Long usuarioId, Long id) {
        cobrancas.reabrir(id, usuarioId);
        return responder(obter(usuarioId, id));
    }

    private CobrancaResposta gravar(Cobranca cobranca) {
        try {
            // Flush grava já, para o erro do banco aparecer aqui e não só no fim da transação.
            return responder(cobrancas.saveAndFlush(cobranca));
        } catch (DataIntegrityViolationException e) {
            // O cliente foi excluído por outra requisição logo depois de o encontrarmos.
            throw clienteInvalido();
        }
    }

    private CobrancaResposta responder(Cobranca cobranca) {
        return CobrancaResposta.de(cobranca, LocalDate.now(relogio));
    }

    private Cobranca obter(Long usuarioId, Long id) {
        return cobrancas.findByIdAndUsuarioId(id, usuarioId).orElseThrow(CobrancaService::naoEncontrada);
    }

    /** O clienteId vem do corpo: sem conferir o dono, daria para ler o nome do cliente de outra conta. */
    private Cliente obterCliente(Long usuarioId, Long clienteId) {
        return clientes.findByIdAndUsuarioId(clienteId, usuarioId).orElseThrow(CobrancaService::clienteInvalido);
    }

    private static ErroDeNegocio naoEncontrada() {
        return ErroDeNegocio.de(CodigoErro.NAO_ENCONTRADO);
    }

    private static ErroDeNegocio clienteInvalido() {
        return ErroDeNegocio.noCampo(CodigoErro.VALIDACAO, "clienteId", "Cliente não encontrado.");
    }
}
