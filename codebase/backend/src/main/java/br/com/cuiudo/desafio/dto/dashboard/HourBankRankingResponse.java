package br.com.cuiudo.desafio.dto.dashboard;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Posição de um aluno ativo no ranking de banco de horas.")
public record HourBankRankingResponse(
        @Schema(description = "Posição do aluno no ranking.", example = "1") int posicao,
        @Schema(description = "Identificador do aluno.", example = "12") Long usuarioId,
        @Schema(description = "Nome de exibição do aluno.", example = "Maria Silva") String nomeExibicao,
        @Schema(description = "Saldo líquido em minutos.", example = "300") int saldoMinutos,
        @Schema(description = "Saldo formatado no padrão Xh YYmin.", example = "5h 00min") String saldoFormatado,
        @Schema(description = "Quantidade atual de bloqueios de ofensiva.", example = "2") int bloqueios) {
}
