package br.com.cobrai.config;

import java.io.Serializable;

/** O que fica guardado na sessão: só o id. Nome e e-mail são lidos do banco quando necessários. */
public record UsuarioLogado(Long id) implements Serializable {
}
