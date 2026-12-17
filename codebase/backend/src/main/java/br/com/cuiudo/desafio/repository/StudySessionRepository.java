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
import br.com.cuiudo.desafio.domain.PendingTimeoutAlert;
import br.com.cuiudo.desafio.domain.StudySession;

@Repository
public class StudySessionRepository {

    private final JdbcTemplate jdbcTemplate;
    private final RowMapper<ActiveStudySession> activeMapper = this::mapActiveSession;
    private final RowMapper<OnlineStudySession> onlineMapper = this::mapOnlineSession;
    private final RowMapper<StudySession> sessionMapper = this::mapStudySession;
    private final RowMapper<PendingTimeoutAlert> timeoutAlertMapper = this::mapPendingTimeoutAlert;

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

    public List<StudySession> findExpiredActiveSessions(String cutoffIsoUtc) {
        return jdbcTemplate.query("""
                SELECT id, user_id, content_id, started_at, last_checkpoint_at, ended_at,
                       status, total_credited_minutes, timeout_notified
                  FROM study_sessions
                 WHERE status = 'EM_ANDAMENTO' AND started_at <= ?
                 ORDER BY started_at ASC
                """, sessionMapper, cutoffIsoUtc);
    }

    public List<StudySession> findActiveSessionsWithCheckpointBefore(String cutoffIsoUtc) {
        return jdbcTemplate.query("""
                SELECT id, user_id, content_id, started_at, last_checkpoint_at, ended_at,
                       status, total_credited_minutes, timeout_notified
                  FROM study_sessions
                 WHERE status = 'EM_ANDAMENTO'
                   AND started_at < ?
                   AND last_checkpoint_at < ?
                 ORDER BY started_at ASC
                """, sessionMapper, cutoffIsoUtc, cutoffIsoUtc);
    }

    public int updateCheckpoint(Long sessionId, String newLastCheckpointIso,
            int newTotalCreditedMinutes, String updatedAtIso) {
        return jdbcTemplate.update("""
                UPDATE study_sessions
                   SET last_checkpoint_at = ?,
                       total_credited_minutes = ?,
                       updated_at = ?
                 WHERE id = ? AND status = 'EM_ANDAMENTO'
                """, newLastCheckpointIso, newTotalCreditedMinutes, updatedAtIso, sessionId);
    }

    public Optional<PendingTimeoutAlert> findPendingTimeoutAlertByUserId(Long userId) {
        return jdbcTemplate.query("""
                SELECT ss.id AS session_id, c.name AS content_name, ss.total_credited_minutes
                  FROM study_sessions ss
                  INNER JOIN contents c ON c.id = ss.content_id
                 WHERE ss.user_id = ?
                   AND ss.status = 'FINALIZADA_TIMEOUT_2H'
                   AND ss.timeout_notified = 0
                 ORDER BY ss.ended_at DESC, ss.id DESC
                 LIMIT 1
                """, timeoutAlertMapper, userId).stream().findFirst();
    }

    public Optional<StudySession> findById(Long sessionId) {
        return jdbcTemplate.query("""
                SELECT id, user_id, content_id, started_at, last_checkpoint_at, ended_at,
                       status, total_credited_minutes, timeout_notified
                  FROM study_sessions
                 WHERE id = ?
                 LIMIT 1
                """, sessionMapper, sessionId).stream().findFirst();
    }

    public int markTimeoutNotified(Long sessionId, Long userId, String updatedAtIso) {
        return jdbcTemplate.update("""
                UPDATE study_sessions
                   SET timeout_notified = 1, updated_at = ?
                 WHERE id = ? AND user_id = ? AND status = 'FINALIZADA_TIMEOUT_2H'
                """, updatedAtIso, sessionId, userId);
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

    public int finishSessionIfActive(Long sessionId, String newStatus, String endedAtIso,
            String lastCheckpointIso, int totalCreditedMinutes, int timeoutNotified, String updatedAtIso) {
        return jdbcTemplate.update("""
                UPDATE study_sessions
                   SET status = ?, ended_at = ?, last_checkpoint_at = ?,
                       total_credited_minutes = ?, timeout_notified = ?, updated_at = ?
                 WHERE id = ? AND status = 'EM_ANDAMENTO'
                """, newStatus, endedAtIso, lastCheckpointIso, totalCreditedMinutes, timeoutNotified,
                updatedAtIso, sessionId);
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

    private StudySession mapStudySession(ResultSet resultSet, int rowNumber) throws SQLException {
        String endedAt = resultSet.getString("ended_at");
        return new StudySession(
                resultSet.getLong("id"),
                resultSet.getLong("user_id"),
                resultSet.getLong("content_id"),
                Instant.parse(resultSet.getString("started_at")),
                Instant.parse(resultSet.getString("last_checkpoint_at")),
                endedAt == null ? null : Instant.parse(endedAt),
                resultSet.getString("status"),
                resultSet.getInt("total_credited_minutes"),
                resultSet.getInt("timeout_notified") == 1);
    }

    private PendingTimeoutAlert mapPendingTimeoutAlert(ResultSet resultSet, int rowNumber) throws SQLException {
        return new PendingTimeoutAlert(
                resultSet.getLong("session_id"),
                resultSet.getString("content_name"),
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
