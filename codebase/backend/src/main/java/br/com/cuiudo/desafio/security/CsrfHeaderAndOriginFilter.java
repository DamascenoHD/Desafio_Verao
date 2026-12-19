package br.com.cuiudo.desafio.security;

import java.io.IOException;
import java.time.Instant;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import br.com.cuiudo.desafio.dto.common.ApiErrorResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** Protege as operações mutáveis autenticadas pelo cookie HttpOnly contra CSRF. */
@Component
public class CsrfHeaderAndOriginFilter extends OncePerRequestFilter {

    private static final String REQUIRED_HEADER = "X-Requested-With";
    private static final String REQUIRED_HEADER_VALUE = "CuiudoWeb";
    private static final String ERROR_CODE = "CSRF_BLOQUEADO";
    private static final String ERROR_MESSAGE = "Requisição bloqueada pela proteção de segurança (CSRF).";

    private final boolean enabled;
    private final Set<String> allowedOrigins;
    private final ObjectMapper objectMapper;

    public CsrfHeaderAndOriginFilter(
            @Value("${app.auth.transport-mode:BEARER}") String transportMode,
            @Value("${CORS_ALLOWED_ORIGINS:http://localhost:3000}") String configuredOrigins,
            ObjectMapper objectMapper) {
        this.enabled = "COOKIE_HTTPONLY".equalsIgnoreCase(transportMode);
        this.allowedOrigins = Arrays.stream(configuredOrigins.split(","))
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!enabled) {
            return true;
        }
        String path = resolveRequestPath(request);
        if (!path.startsWith("/api/v1/") || path.startsWith("/api/v1/internal/")) {
            return true;
        }
        return !isMutatingMethod(request.getMethod());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        String requestedWith = request.getHeader(REQUIRED_HEADER);
        String origin = request.getHeader("Origin");
        boolean invalidHeader = !REQUIRED_HEADER_VALUE.equals(requestedWith);
        boolean invalidOrigin = origin != null && !allowedOrigins.contains(origin);

        if (invalidHeader || invalidOrigin) {
            writeForbidden(request, response);
            return;
        }

        filterChain.doFilter(request, response);
    }

    /**
     * Obtém o caminho da aplicação também em cenários de teste/mock onde
     * getServletPath() pode vir vazio, embora requestURI esteja preenchido.
     */
    private String resolveRequestPath(HttpServletRequest request) {
        String servletPath = request.getServletPath();
        if (servletPath != null && !servletPath.isBlank()) {
            return servletPath;
        }

        String requestUri = request.getRequestURI();
        if (requestUri == null || requestUri.isBlank()) {
            return "";
        }

        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isBlank()
                && (requestUri.equals(contextPath) || requestUri.startsWith(contextPath + "/"))) {
            return requestUri.substring(contextPath.length());
        }
        return requestUri;
    }

    private boolean isMutatingMethod(String method) {
        return "POST".equalsIgnoreCase(method)
                || "PUT".equalsIgnoreCase(method)
                || "PATCH".equalsIgnoreCase(method)
                || "DELETE".equalsIgnoreCase(method);
    }

    private void writeForbidden(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String correlationId = MDC.get("correlationId");
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = "sistema";
        }
        ApiErrorResponse body = new ApiErrorResponse(
                Instant.now(), HttpStatus.FORBIDDEN.value(), ERROR_CODE, ERROR_MESSAGE,
                request.getRequestURI(), correlationId, java.util.List.of());
        response.setStatus(HttpStatus.FORBIDDEN.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.setHeader("X-Correlation-Id", correlationId);
        objectMapper.writeValue(response.getWriter(), body);
    }
}
