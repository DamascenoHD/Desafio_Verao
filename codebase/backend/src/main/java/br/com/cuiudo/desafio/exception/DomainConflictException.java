package br.com.cuiudo.desafio.exception;

import org.springframework.http.HttpStatus;

public class DomainConflictException extends ApiException {
    public DomainConflictException(String message) {
        super(HttpStatus.CONFLICT, "CONFLITO_REGRA_NEGOCIO", message);
    }
}
