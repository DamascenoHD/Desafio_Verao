package br.com.cuiudo.desafio.exception;

import org.springframework.http.HttpStatus;

public class DomainNotFoundException extends ApiException {
    public DomainNotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, "RECURSO_NAO_ENCONTRADO", message);
    }
}
