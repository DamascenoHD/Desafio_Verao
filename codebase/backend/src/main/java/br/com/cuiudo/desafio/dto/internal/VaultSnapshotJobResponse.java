package br.com.cuiudo.desafio.dto.internal;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Resultado do snapshot validado do banco SQLite e, quando habilitado, enviado ao GCS Vault.")
public record VaultSnapshotJobResponse(
        @Schema(description = "Caminho lógico do snapshot no Vault.", example = "snapshots/2026/12/cuiudo-vault-20261218-153000Z.db") String arquivo,
        @Schema(description = "Hash SHA-256 hexadecimal do arquivo SQLite.", example = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa") String sha256,
        @Schema(description = "Resultado da verificação PRAGMA integrity_check.", example = "ok") String integridade) {
}
