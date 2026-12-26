package br.com.cobrai.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/csrf")
class CsrfController {

    @GetMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void gravarCookie(CsrfToken token) {
        // O token só é criado quando alguém o lê. Esta leitura faz o cookie ir na resposta.
        token.getToken();
    }
}
