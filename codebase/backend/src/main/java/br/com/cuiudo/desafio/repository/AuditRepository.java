package br.com.cuiudo.desafio.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import br.com.cuiudo.desafio.dto.admin.AuditLogResponse;

@Repository
public class AuditRepository {

    private final JdbcTemplate jdbcTemplate;

    public AuditRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }


    public List<AuditLogResponse> findAuditLogsPaginated(int limit, int offset) {
        return jdbcTemplate.query("""
                SELECT a.id,
                       admin_u.display_name AS admin_name,
                       target_u.display_name AS target_name,
                       a.action_type,
                       a.session_id,
                       a.content_id,
                       a.minutes_delta AS delta_minutes,
                       a.cards_delta AS delta_block_cards,
                       a.reason,
                       a.created_at
                  FROM admin_adjustments a
                  INNER JOIN users admin_u ON admin_u.id = a.admin_user_id
                  INNER JOIN users target_u ON target_u.id = a.target_user_id
                 ORDER BY a.created_at DESC, a.id DESC
                 LIMIT ? OFFSET ?
                """, (rs, rowNumber) -> new AuditLogResponse(
                rs.getLong("id"),
                rs.getString("admin_name"),
                rs.getString("target_name"),
                rs.getString("action_type"),
                getNullableLong(rs, "session_id"),
                getNullableLong(rs, "content_id"),
                rs.getInt("delta_minutes"),
                rs.getInt("delta_block_cards"),
                rs.getString("reason"),
                Instant.parse(rs.getString("created_at"))), limit, offset);
    }

    /**
     * Lê chaves estrangeiras opcionais de forma compatível com o driver SQLite.
     * O método getObject(coluna, Long.class) não é suportado de forma consistente
     * por todos os drivers JDBC usados no projeto.
     */
    private Long getNullableLong(ResultSet resultSet, String columnName) throws SQLException {
        long value = resultSet.getLong(columnName);
        return resultSet.wasNull() ? null : value;
    }

    public Long insertAdminAdjustment(long adminUserId, long targetUserId, String actionType,
            Long sessionId, Long contentId, Integer minutesDelta, Integer cardsDelta,
            String reason, String createdAt) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO admin_adjustments (
                    admin_user_id, target_user_id, action_type, session_id, content_id,
                    minutes_delta, cards_delta, reason, created_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                RETURNING id
                """, Long.class, adminUserId, targetUserId, actionType, sessionId, contentId,
                minutesDelta, cardsDelta, reason, createdAt);
    }
}
