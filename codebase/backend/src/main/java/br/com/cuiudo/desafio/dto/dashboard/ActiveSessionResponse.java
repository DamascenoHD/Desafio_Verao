package br.com.cuiudo.desafio.dto.dashboard;

import java.time.Instant;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Sessão de estudo atualmente em andamento.")
public record ActiveSessionResponse(
        @Schema(description = "Identificador da sessão.", example = "45") Long id,
        @Schema(description = "Identificador do conteúdo.", example = "3") Long conteudoId,
        @Schema(description = "Nome do conteúdo estudado.", example = "ALC") String conteudoNome,
        @Schema(description = "Instante de início em UTC.", example = "2026-12-10T18:00:00Z") Instant iniciadaEm,
        @Schema(description = "Limite máximo da sessão em UTC.", example = "2026-12-10T20:00:00Z") Instant limiteEm,
        @Schema(description = "Minutos decorridos na sessão.", example = "118") int minutosDecorridos,
        @Schema(description = "Tempo decorrido formatado como HH:mm.", example = "01:58") String tempoFormatado) {
}
