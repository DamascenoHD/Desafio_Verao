package br.com.cuiudo.desafio.dto.common;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Mensagem padronizada retornada pela API.")
public record MessageResponse(
        @Schema(description = "Mensagem em português do Brasil.", example = "Operação realizada com sucesso.")
        String mensagem) {
}
