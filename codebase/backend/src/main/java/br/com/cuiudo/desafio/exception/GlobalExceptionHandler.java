package br.com.cuiudo.desafio.exception;

import java.time.Instant;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.http.converter.HttpMessageNotReadableException;

import br.com.cuiudo.desafio.dto.common.ApiErrorResponse;
import br.com.cuiudo.desafio.exception.ApiException;
import br.com.cuiudo.desafio.dto.common.FieldErrorDetail;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ApiErrorResponse> handleApiException(ApiException exception, HttpServletRequest request) {
        LOGGER.warn("Requisição rejeitada por regra de domínio. correlationId={} erro={}",
                correlationId(), exception.getErrorCode());
        return response(exception.getStatus(), exception.getErrorCode(), exception.getMessage(), request, List.of());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleMethodArgumentNotValid(
            MethodArgumentNotValidException exception, HttpServletRequest request) {
        List<FieldErrorDetail> details = exception.getBindingResult().getFieldErrors().stream()
                .map(this::toFieldErrorDetail)
                .toList();
        LOGGER.warn("Requisição rejeitada por falha de validação. correlationId={}", correlationId());
        return response(HttpStatus.BAD_REQUEST, "ERRO_VALIDACAO",
                "Um ou mais campos possuem valores inválidos.", request, details);
    }

    @ExceptionHandler({ConstraintViolationException.class, MethodArgumentTypeMismatchException.class,
            HttpMessageNotReadableException.class, MissingServletRequestParameterException.class,
            HandlerMethodValidationException.class})
    public ResponseEntity<ApiErrorResponse> handleInvalidRequest(Exception exception, HttpServletRequest request) {
        List<FieldErrorDetail> details;
        if (exception instanceof ConstraintViolationException constraintException) {
            details = constraintException.getConstraintViolations().stream()
                    .map(this::toConstraintDetail)
                    .toList();
        } else if (exception instanceof MethodArgumentTypeMismatchException mismatch) {
            details = List.of(new FieldErrorDetail(mismatch.getName(),
                    "O parâmetro informado possui formato inválido."));
        } else if (exception instanceof MissingServletRequestParameterException missing) {
            details = List.of(new FieldErrorDetail(missing.getParameterName(),
                    "O parâmetro obrigatório não foi informado."));
        } else {
            details = List.of(new FieldErrorDetail("corpo",
                    "O corpo da requisição está ausente ou em formato inválido."));
        }
        LOGGER.warn("Requisição inválida. correlationId={} detalhe={}", correlationId(), exception.getMessage());
        return response(HttpStatus.BAD_REQUEST, "REQUISICAO_INVALIDA",
                "A requisição enviada é inválida.", request, details);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleUnexpectedException(
            Exception exception, HttpServletRequest request) {
        LOGGER.error("Erro interno não tratado. correlationId={}", correlationId(), exception);
        return response(HttpStatus.INTERNAL_SERVER_ERROR, "ERRO_INTERNO",
                "Ocorreu um erro inesperado. Tente novamente mais tarde.", request, List.of());
    }

    private FieldErrorDetail toFieldErrorDetail(FieldError fieldError) {
        return new FieldErrorDetail(fieldError.getField(), fieldError.getDefaultMessage());
    }

    private FieldErrorDetail toConstraintDetail(ConstraintViolation<?> violation) {
        String path = violation.getPropertyPath() == null ? "campo" : violation.getPropertyPath().toString();
        int separator = path.lastIndexOf('.');
        if (separator >= 0) {
            path = path.substring(separator + 1);
        }
        return new FieldErrorDetail(path, violation.getMessage());
    }

    private ResponseEntity<ApiErrorResponse> response(HttpStatus status, String errorCode, String message,
            HttpServletRequest request, List<FieldErrorDetail> details) {
        ApiErrorResponse body = new ApiErrorResponse(Instant.now(), status.value(), errorCode, message,
                request.getRequestURI(), correlationId(), details);
        return ResponseEntity.status(status).body(body);
    }

    private String correlationId() {
        String value = MDC.get("correlationId");
        return value == null || value.isBlank() ? "sistema" : value;
    }
}
