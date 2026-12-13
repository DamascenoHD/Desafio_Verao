package br.com.cuiudo.desafio.dto.admin;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Dados para remoção administrativa de horas creditadas.")
public record RemoveHoursRequest(
        @NotNull(message = "A quantidade de minutos a remover é obrigatória.")
        @Min(value = 1, message = "A quantidade de minutos a remover deve ser maior que zero.")
        @Max(value = 120, message = "A quantidade de minutos a remover não pode ultrapassar 120.")
        @Schema(description = "Quantidade de minutos a remover.", example = "60") Integer minutosRemover,
        @NotBlank(message = "O motivo da remoção é obrigatório.")
        @Size(min = 3, max = 255, message = "O motivo deve possuir entre 3 e 255 caracteres.")
        @Schema(description = "Justificativa da remoção.", example = "Esqueceu de finalizar") String motivo) {
}
