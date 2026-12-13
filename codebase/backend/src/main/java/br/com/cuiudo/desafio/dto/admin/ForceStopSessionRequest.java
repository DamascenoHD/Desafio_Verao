package br.com.cuiudo.desafio.dto.admin;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Dados para encerramento administrativo de sessão esquecida.")
public record ForceStopSessionRequest(
        @NotNull(message = "Os minutos mantidos são obrigatórios.")
        @Min(value = 0, message = "Os minutos mantidos não podem ser negativos.")
        @Max(value = 120, message = "Os minutos mantidos não podem ultrapassar 120.")
        @Schema(description = "Minutos válidos a manter.", example = "30") Integer minutosMantidos,
        @NotBlank(message = "O motivo do encerramento é obrigatório.")
        @Size(min = 3, max = 255, message = "O motivo deve possuir entre 3 e 255 caracteres.")
        @Schema(description = "Justificativa do encerramento.", example = "Esqueceu sessão aberta") String motivo) {
}
