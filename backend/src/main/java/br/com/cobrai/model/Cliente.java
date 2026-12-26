package br.com.cobrai.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

@Entity
public class Cliente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Dono do registro. Não muda depois de criado. */
    @Column(nullable = false, updatable = false)
    private Long usuarioId;

    @Column(nullable = false, length = 120)
    private String nome;

    @Column(length = 15)
    private String telefone;

    @Column(length = 254)
    private String email;

    protected Cliente() {
    }

    public Cliente(Long usuarioId, String nome, String telefone, String email) {
        this.usuarioId = usuarioId;
        alterar(nome, telefone, email);
    }

    public final void alterar(String nome, String telefone, String email) {
        this.nome = nome;
        this.telefone = telefone;
        this.email = email;
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getTelefone() {
        return telefone;
    }

    public String getEmail() {
        return email;
    }
}
