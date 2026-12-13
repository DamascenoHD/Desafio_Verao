package br.com.cuiudo.desafio.dto.dashboard;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Conteúdo mais estudado pelo usuário.")
public record TopContentResponse(
        @Schema(description = "Posição no ranking.", example = "1") int posicao,
        @Schema(description = "Identificador do conteúdo.", example = "1") Long conteudoId,
        @Schema(description = "Nome do conteúdo.", example = "AOC") String conteudoNome,
        @Schema(description = "Total de minutos estudados.", example = "1320") int minutosTotais,
        @Schema(description = "Tempo total formatado.", example = "22h 00min") String tempoFormatado) {
}
