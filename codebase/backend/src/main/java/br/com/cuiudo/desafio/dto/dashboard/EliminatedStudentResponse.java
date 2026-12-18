package br.com.cuiudo.desafio.dto.dashboard;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Aluno eliminado do desafio, com data e saldo finais.")
public record EliminatedStudentResponse(
        @Schema(description = "Identificador do aluno.", example = "12") Long usuarioId,
        @Schema(description = "Nome de exibição do aluno.", example = "João Silva") String nomeExibicao,
        @Schema(description = "Data da eliminação em YYYY-MM-DD.", example = "2026-12-18", nullable = true) String dataEliminacao,
        @Schema(description = "Saldo final em minutos.", example = "-120") int saldoMinutos,
        @Schema(description = "Saldo final formatado no padrão Xh YYmin.", example = "-2h 00min") String saldoFormatado) {
}
