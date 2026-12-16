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
import br.com.cuiudo.desafio.repository.ContentRepository;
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
    private final ContentRepository contentRepository;

    public ContentController(ContentRepository contentRepository) {
        this.contentRepository = contentRepository;
    }

    @GetMapping
    @Operation(summary = "Listar conteúdos ativos", description = "Retorna o catálogo de conteúdos ativos armazenados no SQLite.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Conteúdos ativos retornados."),
            @ApiResponse(responseCode = "401", description = "Token Bearer ausente, inválido ou expirado.") })
    public ResponseEntity<List<ContentResponse>> listContents() {
        List<ContentResponse> contents = contentRepository.findAllActive().stream()
                .map(content -> new ContentResponse(
                        content.id(), content.name(), content.active(), Instant.parse(content.createdAt())))
                .toList();
        LOGGER.info("Catálogo de conteúdos consultado. activeContents={}", contents.size());
        return ResponseEntity.ok(contents);
    }
}
