package br.com.cuiudo.desafio.dto.dashboard;

import java.util.List;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Calendário mensal com os dias e seus respectivos estados.")
public record CalendarMonthResponse(
        @Schema(description = "Ano consultado.", example = "2026") int ano,
        @Schema(description = "Mês consultado, de 1 a 12.", example = "12") int mes,
        @Schema(description = "Dias do mês consultado, incluindo estados consolidados e o estado ao vivo do dia atual.") List<CalendarDayResponse> dias) {
}
