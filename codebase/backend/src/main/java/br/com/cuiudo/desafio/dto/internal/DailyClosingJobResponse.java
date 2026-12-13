package br.com.cuiudo.desafio.dto.internal;

import java.util.List;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Resultado demonstrativo do job de fechamento diário.")
public record DailyClosingJobResponse(
        @Schema(description = "Datas que seriam fechadas pelo job.", example = "[\"2026-12-09\"]") List<String> diasFechados,
        @Schema(description = "Mensagem do resultado.", example = "Fechamento concluído.") String mensagem) {
}
