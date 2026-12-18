package br.com.cuiudo.desafio.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import br.com.cuiudo.desafio.domain.TopContentAggregate;
import br.com.cuiudo.desafio.domain.StudySessionSlice;

@Repository
public class StudySliceRepository {

    private final JdbcTemplate jdbcTemplate;
    private final RowMapper<TopContentAggregate> topContentMapper = this::mapTopContent;
    private final RowMapper<StudySessionSlice> sessionSliceMapper = this::mapSessionSlice;

    public StudySliceRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void upsertSlice(Long sessionId, Long userId, Long contentId, String referenceDate,
            int deltaMinutes, String nowIso) {
        jdbcTemplate.update("""
                INSERT INTO study_session_daily_slices (
                    session_id, user_id, content_id, reference_date,
                    credited_minutes, removed_minutes, created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, 0, ?, ?)
                ON CONFLICT(session_id, reference_date) DO UPDATE SET
                    credited_minutes = credited_minutes + excluded.credited_minutes,
                    updated_at = excluded.updated_at
                """, sessionId, userId, contentId, referenceDate, deltaMinutes, nowIso, nowIso);
    }


    public List<StudySessionSlice> findSlicesBySessionOrderByDateDesc(Long sessionId) {
        return jdbcTemplate.query("""
                SELECT id, session_id, user_id, content_id, reference_date,
                       credited_minutes, removed_minutes
                  FROM study_session_daily_slices
                 WHERE session_id = ?
                 ORDER BY reference_date DESC, id DESC
                """, sessionSliceMapper, sessionId);
    }

    public int addRemovedMinutesToSlice(Long sliceId, int deltaRemoved, String updatedAtIso) {
        return jdbcTemplate.update("""
                UPDATE study_session_daily_slices
                   SET removed_minutes = removed_minutes + ?, updated_at = ?
                 WHERE id = ? AND removed_minutes + ? <= credited_minutes
                """, deltaRemoved, updatedAtIso, sliceId, deltaRemoved);
    }

    public List<TopContentAggregate> findTop3ContentsByUser(Long userId) {
        return jdbcTemplate.query("""
                SELECT
                    c.id AS content_id,
                    c.name AS content_name,
                    SUM(s.credited_minutes - s.removed_minutes) AS total_net_minutes
                FROM study_session_daily_slices s
                INNER JOIN contents c ON c.id = s.content_id
                WHERE s.user_id = ?
                GROUP BY c.id, c.name
                HAVING SUM(s.credited_minutes - s.removed_minutes) > 0
                ORDER BY total_net_minutes DESC, c.name ASC
                LIMIT 3
                """, topContentMapper, userId);
    }

    public int sumNetMinutesByUserAndDate(Long userId, String referenceDate) {
        Integer total = jdbcTemplate.queryForObject("""
                SELECT COALESCE(SUM(credited_minutes - removed_minutes), 0) AS today_net_minutes
                  FROM study_session_daily_slices
                 WHERE user_id = ? AND reference_date = ?
                """, Integer.class, userId, referenceDate);
        return total == null ? 0 : total;
    }

    /** Soma os minutos líquidos fatiados no dia para alunos ativos não isentos. */
    public Map<Long, Integer> findNetMinutesByDateForActiveChallengeStudents(String referenceDate) {
        Map<Long, Integer> minutesByUser = new LinkedHashMap<>();
        jdbcTemplate.query("""
                SELECT s.user_id, COALESCE(SUM(s.credited_minutes - s.removed_minutes), 0) AS net_minutes
                  FROM study_session_daily_slices s
                  INNER JOIN users u ON u.id = s.user_id
                 WHERE s.reference_date = ?
                   AND u.role = 'STUDENT'
                   AND u.is_challenge_exempt = 0
                   AND u.status = 'ATIVO'
                   AND u.deleted_at IS NULL
                 GROUP BY s.user_id
                """, (org.springframework.jdbc.core.RowCallbackHandler) rs -> {
                    minutesByUser.put(rs.getLong("user_id"), rs.getInt("net_minutes"));
                }, referenceDate);
        return Map.copyOf(minutesByUser);
    }

    private StudySessionSlice mapSessionSlice(ResultSet resultSet, int rowNumber) throws SQLException {
        return new StudySessionSlice(
                resultSet.getLong("id"),
                resultSet.getLong("session_id"),
                resultSet.getLong("user_id"),
                resultSet.getLong("content_id"),
                resultSet.getString("reference_date"),
                resultSet.getInt("credited_minutes"),
                resultSet.getInt("removed_minutes"));
    }

    private TopContentAggregate mapTopContent(ResultSet resultSet, int rowNumber) throws SQLException {
        return new TopContentAggregate(
                resultSet.getLong("content_id"),
                resultSet.getString("content_name"),
                resultSet.getInt("total_net_minutes"));
    }
}
