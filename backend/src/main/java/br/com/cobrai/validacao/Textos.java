package br.com.cobrai.validacao;

import java.util.Locale;

/** Limpeza e regras de texto usadas por todos os DTOs de entrada. */
public final class Textos {

    /** Nenhum caractere de controle (quebra de linha, nulo etc.). O PostgreSQL recusa o nulo. */
    public static final String SEM_CONTROLE = "\\P{Cc}*";
    public static final String MSG_CONTROLE = "Remova os caracteres inválidos.";

    /** Só o formato básico: a única prova de que um e-mail existe é enviar mensagem para ele. */
    public static final String EMAIL = "(?!.*\\.\\.)[a-z0-9._%+'-]+@[a-z0-9][a-z0-9.-]*\\.[a-z0-9-]{2,}";
    public static final String MSG_EMAIL = "Informe um e-mail válido.";

    private Textos() {
    }

    /** Tira os espaços das pontas e trata texto vazio como ausente (null). */
    public static String limpar(String texto) {
        if (texto == null) {
            return null;
        }
        String limpo = texto.strip();
        return limpo.isEmpty() ? null : limpo;
    }

    /** Ana@X.com e ana@x.com são o mesmo endereço. */
    public static String limparEmail(String email) {
        String limpo = limpar(email);
        return limpo == null ? null : limpo.toLowerCase(Locale.ROOT);
    }
}
