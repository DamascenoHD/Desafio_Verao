package br.com.cuiudo.desafio.dto.dashboard;

import java.time.LocalDate;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Resumo de estudo e situação de um dia do calendário.")
public record CalendarDayResponse(
        @Schema(description = "Data do calendário.", example = "2026-12-09") LocalDate data,
        @Schema(description = "Status visual: VERDE, AMARELO, VERMELHO, CAVEIRA, NEUTRO ou EM_ABERTO.", example = "VERDE") String status,
        @Schema(description = "Minutos estudados no dia.", example = "135") int minutosEstudados,
        @Schema(description = "Indica se uma carta de bloqueio foi consumida.", example = "false") boolean bloqueioGasto) {
}
