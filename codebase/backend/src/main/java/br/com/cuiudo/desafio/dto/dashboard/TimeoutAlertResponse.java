package br.com.cuiudo.desafio.dto.dashboard;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Aviso de uma sessão encerrada pelo limite de duas horas.")
public record TimeoutAlertResponse(
        @Schema(description = "Identificador da sessão encerrada.", example = "45") Long sessaoId,
        @Schema(description = "Nome do conteúdo estudado.", example = "ALC") String conteudoNome,
        @Schema(description = "Minutos creditados ao usuário.", example = "120") int minutosCreditados,
        @Schema(description = "Mensagem apresentada ao usuário.", example = "Sua sessão atingiu o limite de 2 horas e foi finalizada automaticamente.") String mensagem) {
}
