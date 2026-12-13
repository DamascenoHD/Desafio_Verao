package br.com.cuiudo.desafio.dto.auth;

import java.time.Instant;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Resumo de um usuário do Desafio Cuiudo.")
public record UserSummaryResponse(
        @Schema(description = "Identificador do usuário.", example = "2") Long id,
        @Schema(description = "Nome de usuário.", example = "guilherme") String username,
        @Schema(description = "Nome de exibição.", example = "Guilherme Ottz") String nomeExibicao,
        @Schema(description = "Perfil do usuário: MASTER ou STUDENT.", example = "STUDENT") String perfil,
        @Schema(description = "Estado do usuário: ATIVO, ELIMINADO ou REMOVIDO.", example = "ATIVO") String status,
        @Schema(description = "Indica se o usuário é isento das regras do desafio.", example = "false") boolean isentoDesafio,
        @Schema(description = "Saldo atual em minutos.", example = "240") int saldoMinutos,
        @Schema(description = "Saldo formatado para exibição.", example = "4h 00min") String saldoFormatado,
        @Schema(description = "Quantidade de cartas de bloqueio disponíveis.", example = "2") int bloqueios,
        @Schema(description = "Data de eliminação em UTC; nula para usuários não eliminados.", example = "2026-12-10T23:59:59Z") Instant dataEliminacao) {
}
