package br.com.cuiudo.desafio.dto.content;

import java.time.Instant;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Representação de um conteúdo de estudo.")
public record ContentResponse(
        @Schema(description = "Identificador do conteúdo.", example = "1") Long id,
        @Schema(description = "Nome do conteúdo.", example = "AOC") String nome,
        @Schema(description = "Indica se o conteúdo está ativo.", example = "true") boolean ativo,
        @Schema(description = "Data de criação em UTC.", example = "2026-12-01T12:00:00Z") Instant criadoEm) {
}
