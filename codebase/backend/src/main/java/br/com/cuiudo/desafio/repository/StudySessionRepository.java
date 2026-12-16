package br.com.cuiudo.desafio.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import br.com.cuiudo.desafio.domain.ActiveStudySession;
import br.com.cuiudo.desafio.domain.OnlineStudySession;

@Repository
public class StudySessionRepository {

    private final JdbcTemplate jdbcTemplate;
    private final RowMapper<ActiveStudySession> activeMapper = this::mapActiveSession;
    private final RowMapper<OnlineStudySession> onlineMapper = this::mapOnlineSession;

    public StudySessionRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<ActiveStudySession> findActiveByUserId(Long userId) {
        return jdbcTemplate.query("""
                SELECT ss.id, ss.user_id, ss.content_id, c.name AS content_name,
                       ss.started_at, ss.last_checkpoint_at, ss.total_credited_minutes
                  FROM study_sessions ss
                  INNER JOIN contents c ON c.id = ss.content_id
                 WHERE ss.user_id = ? AND ss.status = 'EM_ANDAMENTO'
                 LIMIT 1
                """, activeMapper, userId).stream().findFirst();
    }

    public Long insertActive(Long userId, Long contentId, String startedAtIso) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO study_sessions (
                    user_id, content_id, started_at, last_checkpoint_at, ended_at, status,
                    total_credited_minutes, removed_minutes, timeout_notified, created_at, updated_at
                ) VALUES (?, ?, ?, ?, NULL, 'EM_ANDAMENTO', 0, 0, 0, ?, ?)
                RETURNING id
                """, Long.class, userId, contentId, startedAtIso, startedAtIso, startedAtIso, startedAtIso);
    }

    public int finishSession(Long sessionId, String status, String endedAtIso,
            String lastCheckpointIso, int totalCreditedMinutes, String updatedAtIso) {
        return jdbcTemplate.update("""
                UPDATE study_sessions
                   SET status = ?, ended_at = ?, last_checkpoint_at = ?,
                       total_credited_minutes = ?, updated_at = ?
                 WHERE id = ? AND status = 'EM_ANDAMENTO'
                """, status, endedAtIso, lastCheckpointIso, totalCreditedMinutes, updatedAtIso, sessionId);
    }

    public List<OnlineStudySession> findAllActiveWithUserAndContent() {
        return jdbcTemplate.query("""
                SELECT
                    ss.id AS session_id,
                    u.id AS user_id,
                    u.display_name,
                    c.id AS content_id,
                    c.name AS content_name,
                    ss.started_at
                FROM study_sessions ss
                INNER JOIN users u ON u.id = ss.user_id
                INNER JOIN contents c ON c.id = ss.content_id
                WHERE ss.status = 'EM_ANDAMENTO'
                  AND u.deleted_at IS NULL
                ORDER BY ss.started_at ASC
                """, onlineMapper);
    }

    private ActiveStudySession mapActiveSession(ResultSet resultSet, int rowNumber) throws SQLException {
        return new ActiveStudySession(
                resultSet.getLong("id"),
                resultSet.getLong("user_id"),
                resultSet.getLong("content_id"),
                resultSet.getString("content_name"),
                Instant.parse(resultSet.getString("started_at")),
                Instant.parse(resultSet.getString("last_checkpoint_at")),
                resultSet.getInt("total_credited_minutes"));
    }

    private OnlineStudySession mapOnlineSession(ResultSet resultSet, int rowNumber) throws SQLException {
        return new OnlineStudySession(
                resultSet.getLong("session_id"),
                resultSet.getLong("user_id"),
                resultSet.getString("display_name"),
                resultSet.getLong("content_id"),
                resultSet.getString("content_name"),
                Instant.parse(resultSet.getString("started_at")));
    }
}
