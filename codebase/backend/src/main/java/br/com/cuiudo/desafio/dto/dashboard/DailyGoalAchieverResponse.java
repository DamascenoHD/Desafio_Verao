package br.com.cuiudo.desafio.dto.dashboard;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Aluno ativo que já cumpriu a meta de estudo do dia.")
public record DailyGoalAchieverResponse(
        @Schema(description = "Identificador do aluno.", example = "12") Long usuarioId,
        @Schema(description = "Nome de exibição do aluno.", example = "Maria Silva") String nomeExibicao,
        @Schema(description = "Minutos líquidos estudados no dia atual.", example = "130") int minutosEstudadosHoje,
        @Schema(description = "Tempo estudado no formato Xh YYmin.", example = "2h 10min") String tempoFormatado,
        @Schema(description = "Indica se o aluno possui uma sessão em andamento.", example = "true") boolean estudandoAgora) {
}
