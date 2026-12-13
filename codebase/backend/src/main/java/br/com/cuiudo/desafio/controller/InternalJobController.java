package br.com.cuiudo.desafio.controller;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.cuiudo.desafio.dto.internal.DailyClosingJobResponse;
import br.com.cuiudo.desafio.dto.internal.VaultSnapshotJobResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/v1/internal/jobs")
@Tag(name = "Saúde e Jobs Internos")
public class InternalJobController {

    private static final Logger LOGGER = LoggerFactory.getLogger(InternalJobController.class);
    private static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");

    @PostMapping("/daily-closing")
    @Operation(summary = "Executar fechamento diário", description = "Retorna datas de fechamento fictícias; nenhuma regra de negócio é executada.")
    @SecurityRequirement(name = "internalJobToken")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Fechamento demonstrativo concluído."),
            @ApiResponse(responseCode = "401", description = "Token interno ausente ou inválido no contrato futuro."),
            @ApiResponse(responseCode = "403", description = "Acesso não autorizado no contrato futuro.") })
    public ResponseEntity<DailyClosingJobResponse> dailyClosing() {
        LOGGER.info("Requisição mockada do job de fechamento diário recebida.");
        String yesterday = LocalDate.now(SAO_PAULO).minusDays(1).format(DateTimeFormatter.ISO_LOCAL_DATE);
        return ResponseEntity.ok(new DailyClosingJobResponse(List.of(yesterday), "Fechamento concluído."));
    }

    @PostMapping("/vault-snapshot")
    @Operation(summary = "Executar snapshot do Vault", description = "Retorna metadados fictícios; não gera arquivo, calcula checksum nem envia dados nesta sprint. O contrato aceita token interno ou usuário MASTER.")
    @SecurityRequirements({ @SecurityRequirement(name = "internalJobToken"), @SecurityRequirement(name = "bearerAuth") })
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Metadados demonstrativos do snapshot retornados."),
            @ApiResponse(responseCode = "401", description = "Token interno ausente ou inválido no contrato futuro."),
            @ApiResponse(responseCode = "403", description = "Acesso não autorizado no contrato futuro.") })
    public ResponseEntity<VaultSnapshotJobResponse> vaultSnapshot() {
        LOGGER.info("Requisição mockada do job de snapshot do Vault recebida.");
        return ResponseEntity.ok(new VaultSnapshotJobResponse(
                "cuiudo-vault-20261213T150000Z.db",
                "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa", "OK"));
    }
}
