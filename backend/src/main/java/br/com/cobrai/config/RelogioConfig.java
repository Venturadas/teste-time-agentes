package br.com.cobrai.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class RelogioConfig {

    /**
     * "Hoje" é sempre o dia em São Paulo, qualquer que seja o fuso do servidor. Em UTC, a cobrança
     * ficaria atrasada às 21h da véspera. Como bean, os testes podem usar uma data fixa.
     */
    @Bean
    Clock relogio() {
        return Clock.system(ZoneId.of("America/Sao_Paulo"));
    }
}
