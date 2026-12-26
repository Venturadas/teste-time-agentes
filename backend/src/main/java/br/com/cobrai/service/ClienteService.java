package br.com.cobrai.service;

import br.com.cobrai.dto.ClienteEntrada;
import br.com.cobrai.dto.ClienteResposta;
import br.com.cobrai.dto.FiltroClientes;
import br.com.cobrai.dto.PaginaResposta;
import br.com.cobrai.erro.CodigoErro;
import br.com.cobrai.erro.ErroDeNegocio;
import br.com.cobrai.model.Cliente;
import br.com.cobrai.model.Telefone;
import br.com.cobrai.repository.ClienteRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Todo método recebe o id do usuário logado, vindo da sessão e nunca do corpo da requisição. */
@Service
@Transactional
public class ClienteService {

    private final ClienteRepository clientes;
    private final LimiteDaConta limite;

    ClienteService(ClienteRepository clientes, LimiteDaConta limite) {
        this.clientes = clientes;
        this.limite = limite;
    }

    @Transactional(readOnly = true)
    public PaginaResposta<ClienteResposta> listar(Long usuarioId, FiltroClientes filtro) {
        PageRequest pagina = PageRequest.of(filtro.pagina(), filtro.tamanho());
        return PaginaResposta.de(clientes.buscar(usuarioId, trecho(filtro.busca()), pagina), ClienteResposta::de);
    }

    @Transactional(readOnly = true)
    public ClienteResposta buscar(Long usuarioId, Long id) {
        return ClienteResposta.de(obter(usuarioId, id));
    }

    public ClienteResposta criar(Long usuarioId, ClienteEntrada entrada) {
        limite.autorizarCliente(usuarioId);
        Cliente cliente = new Cliente(usuarioId, entrada.nome(), telefone(entrada), entrada.email());
        return ClienteResposta.de(clientes.save(cliente));
    }

    public ClienteResposta editar(Long usuarioId, Long id, ClienteEntrada entrada) {
        // Não há save: dentro da transação, o JPA percebe a mudança e grava no final.
        Cliente cliente = obter(usuarioId, id);
        cliente.alterar(entrada.nome(), telefone(entrada), entrada.email());
        return ClienteResposta.de(cliente);
    }

    public void excluir(Long usuarioId, Long id) {
        int excluidos;
        try {
            excluidos = clientes.excluir(id, usuarioId);
        } catch (DataIntegrityViolationException e) {
            // Quem decide é a chave estrangeira do banco. Consultar antes não bastaria: outra requisição
            // poderia criar uma cobrança entre a consulta e a exclusão.
            throw ErroDeNegocio.de(CodigoErro.CLIENTE_COM_COBRANCAS);
        }
        if (excluidos == 0) {
            throw ErroDeNegocio.de(CodigoErro.NAO_ENCONTRADO);
        }
    }

    /** Registro alheio e inexistente dão o mesmo 404, para não revelar que o id existe. */
    private Cliente obter(Long usuarioId, Long id) {
        return clientes.findByIdAndUsuarioId(id, usuarioId)
                .orElseThrow(() -> ErroDeNegocio.de(CodigoErro.NAO_ENCONTRADO));
    }

    private static String telefone(ClienteEntrada entrada) {
        return entrada.telefone() == null ? null : Telefone.normalizar(entrada.telefone()).orElseThrow();
    }

    /** No LIKE, % e _ são curingas. A barra antes deles faz valer o caractere digitado. */
    private static String trecho(String busca) {
        if (busca == null) {
            return "%";
        }
        return "%" + busca.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
    }
}
