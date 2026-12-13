package br.com.cuiudo.desafio.controller;

import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.cuiudo.desafio.dto.HealthResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/v1/health")
@Tag(name = "Saúde e Jobs Internos")
public class HealthController {

    private static final Logger LOGGER = LoggerFactory.getLogger(HealthController.class);
    private final JdbcTemplate jdbcTemplate;

    public HealthController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping
    @Operation(summary = "Verificar saúde da API", description = "Executa SELECT 1 no SQLite e informa a disponibilidade do serviço.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Serviço e banco de dados disponíveis."),
            @ApiResponse(responseCode = "503", description = "Serviço indisponível ou banco de dados sem resposta.") })
    public ResponseEntity<HealthResponse> health() {
        try {
            Integer result = jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            if (result == null || result != 1) {
                throw new IllegalStateException("A consulta de verificação SQLite não retornou 1.");
            }
            return ResponseEntity.ok(new HealthResponse("DISPONIVEL", "OK", Instant.now()));
        } catch (DataAccessException | IllegalStateException exception) {
            LOGGER.error("Falha ao verificar a conexão com o banco de dados SQLite.", exception);
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(new HealthResponse("INDISPONIVEL", "ERRO", Instant.now()));
        }
    }
}
