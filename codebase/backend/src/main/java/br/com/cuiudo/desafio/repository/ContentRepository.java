package br.com.cuiudo.desafio.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import br.com.cuiudo.desafio.domain.StudyContent;

@Repository
public class ContentRepository {

    private final JdbcTemplate jdbcTemplate;
    private final RowMapper<StudyContent> rowMapper = this::mapContent;

    public ContentRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<StudyContent> findAllActive() {
        return jdbcTemplate.query("""
                SELECT id, name, is_active, created_by_user_id, created_at, deleted_at
                  FROM contents
                 WHERE is_active = 1
                 ORDER BY name ASC
                """, rowMapper);
    }

    public Optional<StudyContent> findActiveById(Long id) {
        return jdbcTemplate.query("""
                SELECT id, name, is_active, created_by_user_id, created_at, deleted_at
                  FROM contents
                 WHERE id = ? AND is_active = 1
                 LIMIT 1
                """, rowMapper, id).stream().findFirst();
    }

    public int countAll() {
        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM contents", Integer.class);
        return count == null ? 0 : count;
    }

    public Long insert(String name, Long createdByUserId, String createdAt) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO contents (name, is_active, created_by_user_id, created_at, deleted_at)
                VALUES (?, 1, ?, ?, NULL)
                RETURNING id
                """, Long.class, name, createdByUserId, createdAt);
    }

    private StudyContent mapContent(ResultSet resultSet, int rowNumber) throws SQLException {
        return new StudyContent(
                resultSet.getLong("id"),
                resultSet.getString("name"),
                resultSet.getInt("is_active") == 1,
                resultSet.getLong("created_by_user_id"),
                resultSet.getString("created_at"),
                resultSet.getString("deleted_at"));
    }
}
