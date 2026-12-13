package br.com.cuiudo.desafio.dto.dashboard;

import java.time.Instant;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Estudante com sessão de estudo em andamento.")
public record OnlineStudentResponse(
        @Schema(description = "Identificador da sessão.", example = "45") Long sessaoId,
        @Schema(description = "Identificador do estudante.", example = "2") Long usuarioId,
        @Schema(description = "Nome de exibição do estudante.", example = "Guilherme Ottz") String nomeExibicao,
        @Schema(description = "Nome do conteúdo estudado.", example = "ALC") String conteudoNome,
        @Schema(description = "Instante de início em UTC.", example = "2026-12-10T18:00:00Z") Instant iniciadaEm,
        @Schema(description = "Minutos decorridos.", example = "118") int minutosDecorridos,
        @Schema(description = "Tempo decorrido em HH:mm.", example = "01:58") String tempoFormatado) {
}
