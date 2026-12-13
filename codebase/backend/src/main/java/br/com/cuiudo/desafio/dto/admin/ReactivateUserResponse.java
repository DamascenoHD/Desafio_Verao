package br.com.cuiudo.desafio.dto.admin;

import br.com.cuiudo.desafio.dto.auth.UserSummaryResponse;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Resultado da reativação de um usuário.")
public record ReactivateUserResponse(
        @Schema(description = "Mensagem da operação.", example = "Usuário reativado com sucesso.") String mensagem,
        @Schema(description = "Dados do usuário reativado.") UserSummaryResponse usuario) {
}
