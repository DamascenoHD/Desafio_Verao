package br.com.cuiudo.desafio.dto.internal;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Resposta provisória do endpoint reservado ao hardening de produção da Sprint 10; nenhum arquivo é gerado nesta sprint.")
public record VaultSnapshotJobResponse(
        @Schema(description = "Nome ilustrativo do arquivo que será gerado na Sprint 10.", example = "cuiudo-vault-20261213T150000Z.db") String arquivo,
        @Schema(description = "Checksum ilustrativo; o cálculo real será implementado na Sprint 10.", example = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa") String sha256,
        @Schema(description = "Resultado ilustrativo; a verificação real será implementada na Sprint 10.", example = "OK") String integridade) {
}
