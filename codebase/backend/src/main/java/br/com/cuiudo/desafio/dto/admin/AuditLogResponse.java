package br.com.cuiudo.desafio.dto.admin;

import java.time.Instant;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Registro persistido de auditoria de uma ação administrativa.")
public record AuditLogResponse(
        @Schema(description = "Identificador do registro.", example = "1") Long id,
        @Schema(description = "Nome do administrador responsável.", example = "Administrador") String adminNome,
        @Schema(description = "Nome do usuário afetado.", example = "Guilherme Ottz") String usuarioAlvoNome,
        @Schema(description = "Tipo da ação administrativa.", example = "ADMIN_GRANT") String tipoAcao,
        @Schema(description = "Sessão relacionada, se houver.", example = "45") Long sessaoId,
        @Schema(description = "Conteúdo relacionado, se houver.", example = "3") Long conteudoId,
        @Schema(description = "Variação de minutos.", example = "0") int deltaMinutos,
        @Schema(description = "Variação na quantidade de bloqueios.", example = "1") int deltaBloqueios,
        @Schema(description = "Motivo informado.", example = "Reconhecimento de participação.") String motivo,
        @Schema(description = "Instante da ação em UTC.", example = "2026-12-10T19:00:00Z") Instant criadoEm) {
}
