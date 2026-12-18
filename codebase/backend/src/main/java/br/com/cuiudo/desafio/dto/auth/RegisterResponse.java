package br.com.cuiudo.desafio.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Confirmação do cadastro persistido do usuário.")
public record RegisterResponse(
        @Schema(description = "Identificador atribuído ao usuário.", example = "12") Long id,
        @Schema(description = "Nome de usuário cadastrado.", example = "guilherme.ottz") String username,
        @Schema(description = "Nome de exibição cadastrado.", example = "Guilherme Ottz") String nomeExibicao,
        @Schema(description = "Mensagem de confirmação.", example = "Cadastro realizado com sucesso.") String mensagem) {
}
