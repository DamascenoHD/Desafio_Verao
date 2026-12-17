package br.com.cuiudo.desafio.dto.internal;

import java.util.List;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Resultado do job de fechamento diário.")
public record DailyClosingJobResponse(
        @Schema(description = "Datas efetivamente fechadas pelo job.", example = "[\"2026-12-15\"]") List<String> diasFechados,
        @Schema(description = "Mensagem do resultado.", example = "Nenhum dia pendente para fechamento.") String mensagem) {
}
