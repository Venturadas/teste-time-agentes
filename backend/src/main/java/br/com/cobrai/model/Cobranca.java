package br.com.cobrai.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.hibernate.annotations.DynamicUpdate;

/**
 * DynamicUpdate grava só as colunas alteradas. Sem ele, editar a descrição ao mesmo tempo em que
 * outra aba marca como paga regravaria a data de pagamento antiga e o pagamento se perderia.
 */
@Entity
@DynamicUpdate
public class Cobranca {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private Long usuarioId;

    /** LAZY: o cliente só é buscado quando a consulta pede, evitando uma consulta extra por cobrança. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cliente_id", nullable = false)
    private Cliente cliente;

    @Column(nullable = false, length = 200)
    private String descricao;

    /** Dinheiro sempre em BigDecimal: double erra centavos. */
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal valor;

    @Column(nullable = false)
    private LocalDate vencimento;

    /** Nula enquanto a cobrança está em aberto. Só o CobrancaRepository a altera. */
    private LocalDate dataPagamento;

    protected Cobranca() {
    }

    public Cobranca(Long usuarioId, Cliente cliente, String descricao, BigDecimal valor, LocalDate vencimento) {
        this.usuarioId = usuarioId;
        alterar(cliente, descricao, valor, vencimento);
    }

    public final void alterar(Cliente cliente, String descricao, BigDecimal valor, LocalDate vencimento) {
        this.cliente = cliente;
        this.descricao = descricao;
        // 150 e 150.00 são o mesmo valor; a resposta sempre mostra as duas casas.
        // setScale sem arredondamento falha se houver mais de 2 casas, o que a validação já impede.
        this.valor = valor.setScale(2);
        this.vencimento = vencimento;
    }

    public Long getId() {
        return id;
    }

    public Cliente getCliente() {
        return cliente;
    }

    public String getDescricao() {
        return descricao;
    }

    public BigDecimal getValor() {
        return valor;
    }

    public LocalDate getVencimento() {
        return vencimento;
    }

    public LocalDate getDataPagamento() {
        return dataPagamento;
    }
}
