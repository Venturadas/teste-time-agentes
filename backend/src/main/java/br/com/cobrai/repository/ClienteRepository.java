package br.com.cobrai.repository;

import br.com.cobrai.model.Cliente;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

/** Toda consulta recebe o usuarioId: é o que impede ler ou alterar dados de outra conta. */
public interface ClienteRepository extends JpaRepository<Cliente, Long> {

    Optional<Cliente> findByIdAndUsuarioId(Long id, Long usuarioId);

    long countByUsuarioId(Long usuarioId);

    /** O trecho já chega com os curingas; "\" protege os que a pessoa digitou. */
    @Query("""
            select c from Cliente c
            where c.usuarioId = :usuarioId and lower(c.nome) like lower(:trecho) escape '\\'
            order by lower(c.nome), c.id
            """)
    Page<Cliente> buscar(Long usuarioId, String trecho, Pageable pagina);

    /** Devolve quantas linhas apagou: 0 significa que não existe ou é de outro usuário. */
    @Modifying
    @Query("delete from Cliente c where c.id = :id and c.usuarioId = :usuarioId")
    int excluir(Long id, Long usuarioId);

    @Modifying
    @Query("delete from Cliente c where c.usuarioId = :usuarioId")
    void excluirTodosDoUsuario(Long usuarioId);
}
