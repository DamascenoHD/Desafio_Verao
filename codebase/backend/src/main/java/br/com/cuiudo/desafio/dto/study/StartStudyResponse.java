package br.com.cuiudo.desafio.dto.study;

import java.time.Instant;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Resumo da sessão de estudo iniciada.")
public record StartStudyResponse(
        @Schema(description = "Identificador da sessão.", example = "46") Long sessaoId,
        @Schema(description = "Identificador do conteúdo.", example = "1") Long conteudoId,
        @Schema(description = "Nome do conteúdo.", example = "AOC") String conteudoNome,
        @Schema(description = "Instante de início em UTC.", example = "2026-12-13T15:00:00Z") Instant iniciadaEm,
        @Schema(description = "Limite de duas horas em UTC.", example = "2026-12-13T17:00:00Z") Instant limiteEm) {
}
