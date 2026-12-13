package br.com.cuiudo.desafio.dto;

import java.time.Instant;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Estado de disponibilidade da API e do banco SQLite.")
public record HealthResponse(
        @Schema(description = "Estado geral do serviço.", example = "DISPONIVEL") String status,
        @Schema(description = "Resultado da verificação do banco de dados.", example = "OK") String bancoDados,
        @Schema(description = "Instante da verificação em UTC.", example = "2026-12-13T15:30:00Z") Instant timestamp) {
}
