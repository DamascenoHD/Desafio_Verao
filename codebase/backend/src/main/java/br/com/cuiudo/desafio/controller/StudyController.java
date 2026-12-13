package br.com.cuiudo.desafio.controller;

import java.time.Instant;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.cuiudo.desafio.dto.common.MessageResponse;
import br.com.cuiudo.desafio.dto.study.StartStudyRequest;
import br.com.cuiudo.desafio.dto.study.StartStudyResponse;
import br.com.cuiudo.desafio.dto.study.StopStudyResponse;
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

    private static final Logger LOGGER = LoggerFactory.getLogger(StudyController.class);

    @PostMapping("/start")
    @Operation(summary = "Iniciar estudo", description = "Cria uma sessão demonstrativa para o conteúdo informado.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Sessão mockada iniciada."),
            @ApiResponse(responseCode = "400", description = "Identificador do conteúdo inválido."),
            @ApiResponse(responseCode = "401", description = "Usuário não autenticado no contrato futuro."),
            @ApiResponse(responseCode = "403", description = "Usuário sem permissão no contrato futuro."),
            @ApiResponse(responseCode = "404", description = "Conteúdo inexistente no contrato futuro."),
            @ApiResponse(responseCode = "409", description = "Já existe sessão ativa no contrato futuro.") })
    public ResponseEntity<StartStudyResponse> start(@Valid @RequestBody StartStudyRequest request) {
        LOGGER.info("Requisição mockada para iniciar estudo recebida. contentId={}", request.contentId());
        Instant started = Instant.now();
        long contentId = request.contentId().longValue();
        String contentName = contentName(contentId);
        return ResponseEntity.status(HttpStatus.CREATED).body(new StartStudyResponse(
                46L, contentId, contentName, started, started.plusSeconds(2L * 60L * 60L)));
    }

    @PostMapping("/stop")
    @Operation(summary = "Finalizar estudo", description = "Retorna um resumo fictício do encerramento manual da sessão ativa.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Resumo de sessão finalizada retornado."),
            @ApiResponse(responseCode = "401", description = "Usuário não autenticado no contrato futuro."),
            @ApiResponse(responseCode = "404", description = "Sessão ativa não encontrada no contrato futuro."),
            @ApiResponse(responseCode = "409", description = "Conflito de estado no contrato futuro.") })
    public ResponseEntity<StopStudyResponse> stop() {
        LOGGER.info("Requisição mockada para finalizar estudo recebida.");
        return ResponseEntity.ok(new StopStudyResponse(46L, "FINALIZADA_MANUAL", 45, 285,
                "Estudo finalizado! 0h 45min adicionados ao seu banco."));
    }

    @PostMapping("/{sessionId}/ack-timeout")
    @Operation(summary = "Confirmar aviso de timeout", description = "Confirma de forma demonstrativa que o aviso de limite foi exibido.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Notificação confirmada."),
            @ApiResponse(responseCode = "403", description = "Usuário sem acesso à sessão no contrato futuro."),
            @ApiResponse(responseCode = "404", description = "Sessão não encontrada no contrato futuro.") })
    public ResponseEntity<MessageResponse> acknowledgeTimeout(@PathVariable("sessionId") long sessionId) {
        LOGGER.info("Requisição mockada de confirmação de timeout recebida. sessionId={}", sessionId);
        return ResponseEntity.ok(new MessageResponse("Notificação confirmada."));
    }

    private String contentName(long contentId) {
        return Map.of(1L, "AOC", 2L, "ASDL", 3L, "ALC", 4L, "Cálculo I",
                5L, "Engenharia de Software").getOrDefault(contentId, "Conteúdo mockado");
    }
}
