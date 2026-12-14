package br.com.cuiudo.desafio.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class AuditRepository {

    private final JdbcTemplate jdbcTemplate;

    public AuditRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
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
