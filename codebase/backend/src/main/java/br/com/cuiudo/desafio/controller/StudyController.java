package br.com.cuiudo.desafio.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.cuiudo.desafio.dto.common.MessageResponse;
import br.com.cuiudo.desafio.dto.study.StartStudyRequest;
import br.com.cuiudo.desafio.dto.study.StartStudyResponse;
import br.com.cuiudo.desafio.dto.study.StopStudyResponse;
import br.com.cuiudo.desafio.security.AuthenticatedUser;
import br.com.cuiudo.desafio.service.StudyService;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/v1/studies")
@Tag(name = "Sessões de Estudo")
public class StudyController {

    private final StudyService studyService;

    public StudyController(StudyService studyService) {
        this.studyService = studyService;
    }

    @PostMapping("/start")
    @Operation(summary = "Iniciar estudo", description = "Inicia uma sessão real de estudo para o conteúdo ativo selecionado.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Sessão de estudo iniciada."),
            @ApiResponse(responseCode = "400", description = "Identificador do conteúdo inválido."),
            @ApiResponse(responseCode = "401", description = "Token Bearer ausente, inválido ou expirado."),
            @ApiResponse(responseCode = "403", description = "Usuário eliminado ou sem permissão para iniciar estudo."),
            @ApiResponse(responseCode = "404", description = "Conteúdo inexistente ou inativo."),
            @ApiResponse(responseCode = "409", description = "Já existe sessão ativa para o usuário.") })
    public ResponseEntity<StartStudyResponse> start(
            @Valid @RequestBody StartStudyRequest request,
            @AuthenticationPrincipal AuthenticatedUser user) {
        StartStudyResponse response = studyService.startStudy(user.id(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/stop")
    @Operation(summary = "Finalizar estudo", description = "Finaliza manualmente a sessão ativa, credita os minutos e registra as fatias diárias no SQLite.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Sessão finalizada e minutos creditados."),
            @ApiResponse(responseCode = "401", description = "Token Bearer ausente, inválido ou expirado."),
            @ApiResponse(responseCode = "404", description = "Nenhuma sessão ativa encontrada."),
            @ApiResponse(responseCode = "409", description = "A sessão foi finalizada por outra operação.") })
    public ResponseEntity<StopStudyResponse> stop(@AuthenticationPrincipal AuthenticatedUser user) {
        StopStudyResponse response = studyService.stopStudy(user.id());
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{sessionId}/ack-timeout")
    @Operation(summary = "Confirmar aviso de timeout", description = "Marca como confirmado o aviso de uma sessão encerrada automaticamente após atingir o limite configurado.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Aviso de encerramento confirmado."),
            @ApiResponse(responseCode = "400", description = "A sessão não foi encerrada por limite de tempo."),
            @ApiResponse(responseCode = "401", description = "Token Bearer ausente, inválido ou expirado."),
            @ApiResponse(responseCode = "403", description = "A sessão pertence a outro usuário."),
            @ApiResponse(responseCode = "404", description = "Sessão de estudo não encontrada.") })
    public ResponseEntity<MessageResponse> acknowledgeTimeout(
            @PathVariable("sessionId") long sessionId,
            @AuthenticationPrincipal AuthenticatedUser user) {
        MessageResponse response = studyService.acknowledgeTimeout(user.id(), sessionId);
        return ResponseEntity.ok(response);
    }
}
