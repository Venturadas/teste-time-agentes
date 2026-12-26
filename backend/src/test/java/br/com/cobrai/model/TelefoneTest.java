package br.com.cobrai.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class TelefoneTest {

    @ParameterizedTest
    @CsvSource({
            "(11) 98765-4321, 5511987654321",
            "11.3456.7890, 551134567890",
            "55 11 98765-4321, 5511987654321",
            "551134567890, 551134567890",
            "+55 (11) 98765-4321, 5511987654321",
            // 11 dígitos começando com 55 é o DDD 55 (Santa Maria, RS), não o DDI.
            "(55) 98765-4321, 5555987654321",
            "+1 415 555 2671, 14155552671",
            "+4915112345678, 4915112345678"
    })
    void normaliza(String digitado, String esperado) {
        assertThat(Telefone.normalizar(digitado)).contains(esperado);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "987654321", "14155552671123", "+55 98765-4321", "+1234567", "+1234567890123456",
            "011987654321", "01187654321", "+0123456789", "11 98765-4321 ramal 2", "11+987654321", "()", "+",
            "(11) 98765\n4321", "١١٩٨٧٦٥٤٣٢١"
    })
    void recusa(String digitado) {
        assertThat(Telefone.normalizar(digitado)).isEmpty();
    }
}
