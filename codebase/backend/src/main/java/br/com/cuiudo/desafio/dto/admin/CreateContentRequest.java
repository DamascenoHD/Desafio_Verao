package br.com.cuiudo.desafio.dto.admin;

import jakarta.validation.constraints.NotBlank;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Nome do novo conteúdo de estudo.")
public record CreateContentRequest(
        @NotBlank(message = "O nome do conteúdo é obrigatório.")
        @Schema(description = "Nome do conteúdo.", example = "Engenharia de Software") String nome) {
}
