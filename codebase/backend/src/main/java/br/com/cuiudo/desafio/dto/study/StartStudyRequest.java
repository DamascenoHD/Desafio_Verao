package br.com.cuiudo.desafio.dto.study;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Identificador do conteúdo escolhido para iniciar o estudo.")
public record StartStudyRequest(
        @NotNull(message = "O identificador do conteúdo é obrigatório.")
        @Min(value = 1, message = "O identificador do conteúdo deve ser maior que zero.")
        @Schema(description = "Identificador do conteúdo.", example = "1") Integer contentId) {
}
