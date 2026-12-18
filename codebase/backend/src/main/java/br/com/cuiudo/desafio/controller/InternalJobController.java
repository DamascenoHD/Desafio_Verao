package br.com.cuiudo.desafio.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.cuiudo.desafio.dto.internal.DailyClosingJobResponse;
import br.com.cuiudo.desafio.dto.internal.VaultSnapshotJobResponse;
import br.com.cuiudo.desafio.service.DailyClosingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/v1/internal/jobs")
@Tag(name = "Saúde e Jobs Internos")
public class InternalJobController {

    private static final Logger LOGGER = LoggerFactory.getLogger(InternalJobController.class);

    private final DailyClosingService dailyClosingService;

    public InternalJobController(DailyClosingService dailyClosingService) {
        this.dailyClosingService = dailyClosingService;
    }

    @PostMapping("/daily-closing")
    @Operation(summary = "Executar fechamento diário", description = "Executa o fechamento transacional idempotente de todos os dias pendentes.")
    @SecurityRequirement(name = "internalJobToken")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Fechamento diário concluído."),
            @ApiResponse(responseCode = "401", description = "Header X-Internal-Job-Token ausente ou inválido."),
            @ApiResponse(responseCode = "403", description = "Token interno não autorizado.") })
    public ResponseEntity<DailyClosingJobResponse> dailyClosing() {
        var closedDates = dailyClosingService.runPendingDailyClosingsForced();
        String message = closedDates.isEmpty()
                ? "Nenhum dia pendente para fechamento."
                : "Fechamento diário executado com sucesso para " + closedDates.size() + " dia(s).";
        LOGGER.info("Job interno de fechamento diário concluído: diasFechados={}", closedDates);
        return ResponseEntity.ok(new DailyClosingJobResponse(closedDates, message));
    }

    @PostMapping("/vault-snapshot")
    @Operation(summary = "Snapshot do Vault (Sprint 10)", description = "Endpoint reservado ao hardening de produção da Sprint 10. Ainda não gera arquivo, calcula checksum nem envia dados. Exige o token interno compartilhado.")
    @SecurityRequirement(name = "internalJobToken")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Resposta provisória do endpoint reservado à Sprint 10."),
            @ApiResponse(responseCode = "401", description = "Header X-Internal-Job-Token ausente ou inválido."),
            @ApiResponse(responseCode = "403", description = "Token interno não autorizado.") })
    public ResponseEntity<VaultSnapshotJobResponse> vaultSnapshot() {
        LOGGER.info("Requisição recebida no endpoint de snapshot do Vault reservado ao hardening da Sprint 10.");
        return ResponseEntity.ok(new VaultSnapshotJobResponse(
                "cuiudo-vault-20261213T150000Z.db",
                "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa", "OK"));
    }
}
