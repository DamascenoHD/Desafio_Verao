package br.com.cuiudo.desafio.controller;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.cuiudo.desafio.dto.auth.UserSummaryResponse;
import br.com.cuiudo.desafio.dto.dashboard.ActiveSessionResponse;
import br.com.cuiudo.desafio.dto.dashboard.CalendarDayResponse;
import br.com.cuiudo.desafio.dto.dashboard.CalendarMonthResponse;
import br.com.cuiudo.desafio.dto.dashboard.DashboardResponse;
import br.com.cuiudo.desafio.dto.dashboard.OnlineStudentResponse;
import br.com.cuiudo.desafio.dto.dashboard.TopContentResponse;
import br.com.cuiudo.desafio.dto.dashboard.TimeoutAlertResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/v1/dashboard")
@Validated
@Tag(name = "Dashboard e Conteúdos")
public class DashboardController {

    private static final Logger LOGGER = LoggerFactory.getLogger(DashboardController.class);
    private static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");

    @GetMapping
    @Operation(summary = "Consultar dashboard", description = "Retorna um payload agregado de demonstração com sessão, calendário e ranking.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Dashboard mockado retornado."),
            @ApiResponse(responseCode = "400", description = "Ano ou mês fora do intervalo permitido."),
            @ApiResponse(responseCode = "401", description = "Usuário não autenticado no contrato futuro.") })
    public ResponseEntity<DashboardResponse> dashboard(
            @Parameter(description = "Ano do calendário (2020 a 2100).")
            @RequestParam(name = "ano", required = false) @Min(value = 2020, message = "O ano deve ser igual ou posterior a 2020.")
            @Max(value = 2100, message = "O ano deve ser igual ou anterior a 2100.") Integer ano,
            @Parameter(description = "Mês do calendário (1 a 12).")
            @RequestParam(name = "mes", required = false) @Min(value = 1, message = "O mês deve estar entre 1 e 12.")
            @Max(value = 12, message = "O mês deve estar entre 1 e 12.") Integer mes) {
        LocalDate today = LocalDate.now(SAO_PAULO);
        int selectedYear = ano == null ? today.getYear() : ano;
        int selectedMonth = mes == null ? today.getMonthValue() : mes;
        LOGGER.info("Requisição mockada de dashboard recebida para ano={} mes={}", selectedYear, selectedMonth);

        YearMonth yearMonth = YearMonth.of(selectedYear, selectedMonth);
        List<CalendarDayResponse> days = List.of(
                new CalendarDayResponse(yearMonth.atDay(1), "VERDE", 135, false),
                new CalendarDayResponse(yearMonth.atDay(2), "AMARELO", 80, false),
                new CalendarDayResponse(yearMonth.atDay(3), "VERMELHO", 45, true),
                new CalendarDayResponse(yearMonth.atDay(4), "NEUTRO", 0, false),
                new CalendarDayResponse(yearMonth.equals(YearMonth.from(today)) ? today : yearMonth.atDay(5),
                        "EM_ABERTO", 70, false));
        CalendarMonthResponse calendar = new CalendarMonthResponse(selectedYear, selectedMonth, days);

        Instant now = Instant.now();
        Instant firstStart = now.minusSeconds(118L * 60L);
        Instant secondStart = now.minusSeconds(42L * 60L);
        ActiveSessionResponse activeSession = new ActiveSessionResponse(45L, 3L, "ALC", firstStart,
                firstStart.plusSeconds(2L * 60L * 60L), 118, "01:58");
        List<OnlineStudentResponse> online = List.of(
                new OnlineStudentResponse(45L, 2L, "Guilherme Ottz", "ALC", firstStart, 118, "01:58"),
                new OnlineStudentResponse(52L, 3L, "Ana Clara", "AOC", secondStart, 42, "00:42"));

        DashboardResponse response = new DashboardResponse(
                new UserSummaryResponse(2L, "guilherme", "Guilherme Ottz", "STUDENT", "ATIVO",
                        false, 240, "4h 00min", 2, null),
                activeSession,
                (TimeoutAlertResponse) null,
                calendar,
                List.of(
                        new TopContentResponse(1, 1L, "AOC", 1320, "22h 00min"),
                        new TopContentResponse(2, 2L, "ASDL", 900, "15h 00min"),
                        new TopContentResponse(3, 3L, "ALC", 540, "9h 00min")),
                online);
        return ResponseEntity.ok(response);
    }
}
