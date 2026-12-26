package br.com.cobrai;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Ponto de entrada. O caminho de uma requisição é sempre o mesmo:
 * controller (HTTP) -> service (regras) -> repository (banco).
 */
@SpringBootApplication
public class CobraiApplication {

    public static void main(String[] args) {
        SpringApplication.run(CobraiApplication.class, args);
    }
}
