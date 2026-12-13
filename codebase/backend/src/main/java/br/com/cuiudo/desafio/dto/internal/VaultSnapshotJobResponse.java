package br.com.cuiudo.desafio.dto.internal;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Resultado demonstrativo do job de snapshot do Vault; nenhum arquivo é gerado nesta sprint.")
public record VaultSnapshotJobResponse(
        @Schema(description = "Nome fictício do arquivo de snapshot.", example = "cuiudo-vault-20261213T150000Z.db") String arquivo,
        @Schema(description = "Checksum SHA-256 demonstrativo.", example = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa") String sha256,
        @Schema(description = "Resultado de integridade demonstrativo.", example = "OK") String integridade) {
}
