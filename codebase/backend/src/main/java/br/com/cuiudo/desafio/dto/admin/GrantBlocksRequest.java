package br.com.cuiudo.desafio.dto.admin;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Dados para concessão administrativa de cartas de bloqueio.")
public record GrantBlocksRequest(
        @NotNull(message = "A quantidade de bloqueios é obrigatória.")
        @Min(value = 1, message = "A quantidade de bloqueios deve ser maior que zero.")
        @Schema(description = "Quantidade de cartas a conceder.", example = "1") Integer quantidade,
        @NotBlank(message = "O motivo da concessão é obrigatório.")
        @Size(min = 3, max = 255, message = "O motivo deve possuir entre 3 e 255 caracteres.")
        @Schema(description = "Justificativa da concessão.", example = "Reconhecimento de participação.") String motivo) {
}
