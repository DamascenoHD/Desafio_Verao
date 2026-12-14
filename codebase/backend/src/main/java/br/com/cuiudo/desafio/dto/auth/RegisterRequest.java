package br.com.cuiudo.desafio.dto.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Dados necessários para o cadastro persistente de um estudante.")
public record RegisterRequest(
        @NotBlank(message = "O nome de usuário é obrigatório.")
        @Size(min = 3, max = 40, message = "O nome de usuário deve possuir entre 3 e 40 caracteres.")
        @Pattern(regexp = "^[a-zA-Z0-9._]+$", message = "O nome de usuário pode conter somente letras, números, ponto e sublinhado.")
        @Schema(description = "Identificador único do usuário.", example = "guilherme.ottz")
        String username,
        @NotBlank(message = "O nome de exibição é obrigatório.")
        @Size(min = 3, max = 80, message = "O nome de exibição deve possuir entre 3 e 80 caracteres.")
        @Schema(description = "Nome exibido na aplicação.", example = "Guilherme Ottz")
        String nomeExibicao,
        @NotBlank(message = "A senha é obrigatória.")
        @Size(min = 6, max = 100, message = "A senha deve possuir entre 6 e 100 caracteres.")
        @Schema(description = "Senha do estudante; armazenada exclusivamente como hash BCrypt.", example = "senha123")
        String password) {
}
