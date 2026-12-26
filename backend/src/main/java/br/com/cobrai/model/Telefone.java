package br.com.cobrai.model;

import java.util.Optional;
import java.util.regex.Pattern;

/** Regras de telefone da seção 6 do contrato. */
public final class Telefone {

    private static final Pattern ESCRITA_ACEITA = Pattern.compile("\\+?[0-9 ().-]+");

    private Telefone() {
    }

    /**
     * Converte o que a pessoa digitou para DDI + número, só dígitos, que é o que o link do WhatsApp exige.
     * Devolve vazio quando não dá para saber com segurança qual é o número.
     */
    public static Optional<String> normalizar(String digitado) {
        if (!ESCRITA_ACEITA.matcher(digitado).matches()) {
            return Optional.empty();
        }
        String digitos = digitado.replaceAll("[^0-9]", "");
        int tamanho = digitos.length();
        // Nenhum DDI ou DDD começa com zero: seria o antigo prefixo de interurbano, que o WhatsApp recusa.
        if (digitos.startsWith("0")) {
            return Optional.empty();
        }
        boolean brasileiroCompleto = digitos.startsWith("55") && (tamanho == 12 || tamanho == 13);
        if (brasileiroCompleto) {
            return Optional.of(digitos);
        }
        if (digitado.startsWith("+")) {
            boolean outroPais = !digitos.startsWith("55") && tamanho >= 8 && tamanho <= 15;
            return outroPais ? Optional.of(digitos) : Optional.empty();
        }
        // Sem "+", 10 ou 11 dígitos são DDD + número brasileiro.
        return tamanho == 10 || tamanho == 11 ? Optional.of("55" + digitos) : Optional.empty();
    }
}
