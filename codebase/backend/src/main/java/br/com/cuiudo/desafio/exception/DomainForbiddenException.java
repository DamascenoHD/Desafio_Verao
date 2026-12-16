package br.com.cuiudo.desafio.exception;

import org.springframework.http.HttpStatus;

public class DomainForbiddenException extends ApiException {
    public DomainForbiddenException(String message) {
        super(HttpStatus.FORBIDDEN, "OPERACAO_NAO_PERMITIDA", message);
    }
}
