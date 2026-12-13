package br.com.cuiudo.desafio.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Resposta de login com token exclusivamente demonstrativo.")
public record LoginResponse(
        @Schema(description = "Token JWT fictício; não é validado nesta sprint.", example = "mock-jwt-token-admin") String token,
        @Schema(description = "Dados resumidos do usuário autenticado.") UserSummaryResponse usuario) {
}
