package br.com.cuiudo.desafio.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.cuiudo.desafio.dto.dashboard.DashboardResponse;
import br.com.cuiudo.desafio.security.AuthenticatedUser;
import br.com.cuiudo.desafio.service.DashboardService;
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

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping
    @Operation(summary = "Consultar dashboard", description = "Retorna os dados persistidos da Home: usuário, sessão ativa, calendário mensal, Top 3 conteúdos e estudantes online.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Dashboard real retornado."),
            @ApiResponse(responseCode = "400", description = "Ano ou mês fora do intervalo permitido."),
            @ApiResponse(responseCode = "401", description = "Token Bearer ausente, inválido ou expirado."),
            @ApiResponse(responseCode = "404", description = "Usuário autenticado não encontrado.") })
    public ResponseEntity<DashboardResponse> dashboard(
            @Parameter(description = "Ano do calendário (2020 a 2100).")
            @RequestParam(name = "ano", required = false)
            @Min(value = 2020, message = "O ano deve ser igual ou posterior a 2020.")
            @Max(value = 2100, message = "O ano deve ser igual ou anterior a 2100.") Integer ano,
            @Parameter(description = "Mês do calendário (1 a 12).")
            @RequestParam(name = "mes", required = false)
            @Min(value = 1, message = "O mês deve estar entre 1 e 12.")
            @Max(value = 12, message = "O mês deve estar entre 1 e 12.") Integer mes,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.ok(dashboardService.getDashboard(user.id(), ano, mes));
    }
}
