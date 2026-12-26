package br.com.cobrai.repository;

import br.com.cobrai.model.Cobranca;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

/**
 * EntityGraph traz o cliente na mesma consulta. Sem ele haveria uma consulta a mais por cobrança
 * da lista (o problema "N+1").
 */
public interface CobrancaRepository extends JpaRepository<Cobranca, Long> {

    /**
     * Ordem da lista: nulls first põe as abertas antes das pagas; entre as abertas, a data de pagamento
     * empata e vale o vencimento. É a mesma ordem do índice criado na migration.
     */
    String ORDEM = " order by c.dataPagamento desc nulls first, c.vencimento, c.id";

    @EntityGraph(attributePaths = "cliente")
    Optional<Cobranca> findByIdAndUsuarioId(Long id, Long usuarioId);

    long countByUsuarioId(Long usuarioId);

    @EntityGraph(attributePaths = "cliente")
    @Query("select c from Cobranca c where c.usuarioId = :usuarioId" + ORDEM)
    Page<Cobranca> todas(Long usuarioId, Pageable pagina);

    @EntityGraph(attributePaths = "cliente")
    @Query("select c from Cobranca c where c.usuarioId = :usuarioId and c.dataPagamento is not null" + ORDEM)
    Page<Cobranca> pagas(Long usuarioId, Pageable pagina);

    @EntityGraph(attributePaths = "cliente")
    @Query("""
            select c from Cobranca c
            where c.usuarioId = :usuarioId and c.dataPagamento is null and c.vencimento < :hoje
            """ + ORDEM)
    Page<Cobranca> atrasadas(Long usuarioId, LocalDate hoje, Pageable pagina);

    @EntityGraph(attributePaths = "cliente")
    @Query("""
            select c from Cobranca c
            where c.usuarioId = :usuarioId and c.dataPagamento is null and c.vencimento >= :hoje
            """ + ORDEM)
    Page<Cobranca> pendentes(Long usuarioId, LocalDate hoje, Pageable pagina);

    @EntityGraph(attributePaths = "cliente")
    @Query("select c from Cobranca c where c.usuarioId = :usuarioId and c.dataPagamento is null" + ORDEM)
    List<Cobranca> proximasEmAberto(Long usuarioId, Limit limite);

    /** As três somas em uma só consulta. O where evita ler pagamentos de outros meses. */
    @Query("""
            select new br.com.cobrai.repository.TotaisDoPainel(
                sum(c.valor) filter (where c.dataPagamento is null),
                sum(c.valor) filter (where c.dataPagamento is null and c.vencimento < :hoje),
                sum(c.valor) filter (where c.dataPagamento is not null))
            from Cobranca c
            where c.usuarioId = :usuarioId
              and (c.dataPagamento is null or c.dataPagamento between :inicioDoMes and :fimDoMes)
            """)
    TotaisDoPainel somar(Long usuarioId, LocalDate hoje, LocalDate inicioDoMes, LocalDate fimDoMes);

    /**
     * Condição e gravação no mesmo comando: com dois cliques ao mesmo tempo, só o primeiro grava a data.
     * clearAutomatically faz a leitura seguinte buscar o valor novo no banco.
     */
    @Modifying(clearAutomatically = true)
    @Query("""
            update Cobranca c set c.dataPagamento = :hoje
            where c.id = :id and c.usuarioId = :usuarioId and c.dataPagamento is null
            """)
    void marcarPaga(Long id, Long usuarioId, LocalDate hoje);

    @Modifying(clearAutomatically = true)
    @Query("update Cobranca c set c.dataPagamento = null where c.id = :id and c.usuarioId = :usuarioId")
    void reabrir(Long id, Long usuarioId);

    @Modifying
    @Query("delete from Cobranca c where c.id = :id and c.usuarioId = :usuarioId")
    int excluir(Long id, Long usuarioId);

    @Modifying
    @Query("delete from Cobranca c where c.usuarioId = :usuarioId")
    void excluirTodasDoUsuario(Long usuarioId);
}
