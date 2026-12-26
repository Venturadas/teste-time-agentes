package br.com.cobrai.repository;

import br.com.cobrai.model.Usuario;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

/**
 * Camada repository: só acesso ao banco, sem regra de negócio.
 * O Spring Data cria a implementação a partir dos nomes dos métodos ou do @Query.
 */
public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByEmail(String email);

    boolean existsByEmail(String email);

    /**
     * Trava a linha do usuário até o fim da transação (select ... for update). Quem pedir a mesma trava
     * espera, então criações e exclusão da mesma conta acontecem uma de cada vez.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Usuario u where u.id = :id")
    Optional<Usuario> travar(Long id);

    @Modifying
    @Query("delete from Usuario u where u.id = :id")
    void excluir(Long id);
}
