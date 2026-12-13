package br.com.cuiudo.desafio.dto.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Nome do novo conteúdo de estudo.")
public record CreateContentRequest(
        @NotBlank(message = "O nome do conteúdo é obrigatório.")
        @Size(min = 2, max = 80, message = "O nome do conteúdo deve possuir entre 2 e 80 caracteres.")
        @Schema(description = "Nome do conteúdo.", example = "Engenharia de Software") String nome) {
}
