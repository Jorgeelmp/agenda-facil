package com.example.agenda.ia;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public class IAIndisponivelException extends ResponseStatusException {

    public IAIndisponivelException(String mensagem) {
        super(HttpStatus.SERVICE_UNAVAILABLE, mensagem);
    }

    public IAIndisponivelException(String mensagem, Throwable causa) {
        super(HttpStatus.SERVICE_UNAVAILABLE, mensagem, causa);
    }
}
