package br.com.cuiudo.desafio.exception;

import org.springframework.http.HttpStatus;

public class DomainBadRequestException extends ApiException {
    public DomainBadRequestException(String message) {
        super(HttpStatus.BAD_REQUEST, "REGRA_NEGOCIO_INVALIDA", message);
    }
}
