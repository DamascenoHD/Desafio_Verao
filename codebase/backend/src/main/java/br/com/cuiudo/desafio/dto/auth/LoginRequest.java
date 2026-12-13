package br.com.cuiudo.desafio.dto.auth;

import jakarta.validation.constraints.NotBlank;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Credenciais usadas para solicitar um token de demonstração.")
public record LoginRequest(
        @NotBlank(message = "O nome de usuário é obrigatório.")
        @Schema(description = "Nome de usuário.", example = "guilherme")
        String username,
        @NotBlank(message = "A senha é obrigatória.")
        @Schema(description = "Senha informada pelo usuário.", example = "123456")
        String password) {
}
