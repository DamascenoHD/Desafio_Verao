package br.com.cuiudo.desafio.dto.admin;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Resultado da concessão de cartas de bloqueio.")
public record GrantBlocksResponse(
        @Schema(description = "Mensagem da operação.", example = "Bloqueios concedidos com sucesso.") String mensagem,
        @Schema(description = "Saldo atual de cartas de bloqueio.", example = "3") int bloqueiosAtuais) {
}
