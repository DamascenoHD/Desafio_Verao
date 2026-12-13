package br.com.cuiudo.desafio.dto.admin;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Resultado da remoção de horas de um usuário.")
public record RemoveHoursResponse(
        @Schema(description = "Mensagem da operação.", example = "Horas removidas com sucesso.") String mensagem,
        @Schema(description = "Saldo atualizado do usuário em minutos.", example = "120") int saldoAtualUsuarioMinutos) {
}
