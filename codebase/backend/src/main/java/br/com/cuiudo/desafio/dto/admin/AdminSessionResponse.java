package br.com.cuiudo.desafio.dto.admin;

import java.time.Instant;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Resumo de sessão de estudo exibido na administração.")
public record AdminSessionResponse(
        @Schema(description = "Identificador da sessão.", example = "45") Long sessaoId,
        @Schema(description = "Identificador do usuário.", example = "2") Long usuarioId,
        @Schema(description = "Nome do usuário.", example = "Guilherme Ottz") String usuarioNome,
        @Schema(description = "Nome do conteúdo.", example = "ALC") String conteudoNome,
        @Schema(description = "Início em UTC.", example = "2026-12-10T18:00:00Z") Instant iniciadaEm,
        @Schema(description = "Finalização em UTC; nula se a sessão estiver em andamento.", example = "2026-12-10T18:45:00Z") Instant finalizadaEm,
        @Schema(description = "Estado da sessão.", example = "EM_ANDAMENTO") String status,
        @Schema(description = "Minutos creditados.", example = "45") int minutosCreditados,
        @Schema(description = "Minutos removidos por ajuste.", example = "0") int minutosRemovidos,
        @Schema(description = "Minutos ainda passíveis de remoção.", example = "45") int minutosRemoviveis) {
}
