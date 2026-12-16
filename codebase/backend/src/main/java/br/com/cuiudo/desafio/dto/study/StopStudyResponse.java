package br.com.cuiudo.desafio.dto.study;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Resumo do encerramento manual de uma sessão persistida.")
public record StopStudyResponse(
        @Schema(description = "Identificador da sessão encerrada.", example = "46") Long sessaoId,
        @Schema(description = "Estado final da sessão.", example = "FINALIZADA_MANUAL") String status,
        @Schema(description = "Minutos creditados.", example = "45") int minutosCreditados,
        @Schema(description = "Saldo atualizado em minutos.", example = "285") int saldoAtualMinutos,
        @Schema(description = "Mensagem exibida ao usuário.", example = "Sessão finalizada com sucesso! +0h 45min creditados no seu banco de horas.") String mensagem) {
}
