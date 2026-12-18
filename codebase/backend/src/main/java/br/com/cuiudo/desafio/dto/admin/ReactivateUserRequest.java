package br.com.cuiudo.desafio.dto.admin;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Dados para reativação administrativa de um estudante eliminado.")
public record ReactivateUserRequest(
        @Min(value = 0, message = "A quantidade de bloqueios extras não pode ser negativa.")
        @Schema(description = "Quantidade opcional de bloqueios extras.", example = "0") Integer bloqueiosExtras,
        @NotBlank(message = "O motivo da reativação é obrigatório.")
        @Size(min = 3, max = 255, message = "O motivo deve possuir entre 3 e 255 caracteres.")
        @Schema(description = "Justificativa da reativação.", example = "Revisão administrativa.") String motivo) {
}
