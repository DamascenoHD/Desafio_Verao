package br.com.cuiudo.desafio.controller;

import java.time.Instant;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.cuiudo.desafio.dto.content.ContentResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/v1/contents")
@Tag(name = "Dashboard e Conteúdos")
public class ContentController {

    private static final Logger LOGGER = LoggerFactory.getLogger(ContentController.class);

    @GetMapping
    @Operation(summary = "Listar conteúdos ativos", description = "Retorna o catálogo mockado disponível para iniciar estudos.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Conteúdos ativos retornados."),
            @ApiResponse(responseCode = "401", description = "Usuário não autenticado no contrato futuro.") })
    public ResponseEntity<List<ContentResponse>> listContents() {
        LOGGER.info("Requisição mockada de listagem de conteúdos recebida.");
        Instant created = Instant.parse("2026-12-01T12:00:00Z");
        return ResponseEntity.ok(List.of(
                new ContentResponse(1L, "AOC", true, created),
                new ContentResponse(2L, "ASDL", true, created),
                new ContentResponse(3L, "ALC", true, created),
                new ContentResponse(4L, "Cálculo I", true, created),
                new ContentResponse(5L, "Engenharia de Software", true, created)));
    }
}
