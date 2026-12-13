package br.com.cuiudo.desafio.dto.common;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Detalhe de um campo que não passou pela validação.")
public record FieldErrorDetail(
        @Schema(description = "Nome do campo inválido.", example = "username")
        String campo,
        @Schema(description = "Motivo da falha de validação em português do Brasil.", example = "O nome de usuário deve possuir ao menos 3 caracteres.")
        String mensagem) {
}
