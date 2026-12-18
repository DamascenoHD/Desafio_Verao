package br.com.cuiudo.desafio.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Resposta de login com token JWT válido para autenticação nas rotas protegidas.")
public record LoginResponse(
        @Schema(description = "Token JWT válido para autenticação nas rotas protegidas.") String token,
        @Schema(description = "Dados resumidos do usuário autenticado.") UserSummaryResponse usuario) {
}
