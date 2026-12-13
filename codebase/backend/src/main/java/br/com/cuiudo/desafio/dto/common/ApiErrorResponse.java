package br.com.cuiudo.desafio.dto.common;

import java.time.Instant;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Contrato padronizado de erro da API.")
public record ApiErrorResponse(
        @Schema(description = "Instante UTC em que o erro foi produzido.", example = "2026-12-13T15:30:00Z")
        Instant timestamp,
        @Schema(description = "Código HTTP.", example = "400")
        int status,
        @Schema(description = "Código semântico do erro em caixa alta.", example = "ERRO_VALIDACAO")
        String erro,
        @Schema(description = "Mensagem geral em português do Brasil.", example = "Um ou mais campos possuem valores inválidos.")
        String mensagem,
        @Schema(description = "Caminho da requisição que originou o erro.", example = "/api/v1/auth/register")
        String caminho,
        @Schema(description = "Identificador de correlação da requisição.", example = "9f2a1c4b-8d3e-4a12-9b10-001122334455")
        String correlationId,
        @Schema(description = "Lista dos campos inválidos; vazia quando não houver detalhe por campo.")
        List<FieldErrorDetail> detalhes) {
}
