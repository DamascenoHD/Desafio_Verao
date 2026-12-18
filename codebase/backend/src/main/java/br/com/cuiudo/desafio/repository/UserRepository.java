package br.com.cuiudo.desafio.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import br.com.cuiudo.desafio.domain.UserAccount;
import br.com.cuiudo.desafio.domain.ChallengeStudentRanking;
import br.com.cuiudo.desafio.domain.EliminatedChallengeStudent;

@Repository
public class UserRepository {

    private final JdbcTemplate jdbcTemplate;

    private final RowMapper<UserAccount> rowMapper = this::mapUser;

    public UserRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<UserAccount> findActiveByUsernameIgnoreCase(String username) {
        return jdbcTemplate.query(
                "SELECT * FROM users WHERE username = ? COLLATE NOCASE AND deleted_at IS NULL AND status <> 'REMOVIDO' LIMIT 1",
                rowMapper, username).stream().findFirst();
    }

    public Optional<UserAccount> findActiveById(Long id) {
        return jdbcTemplate.query(
                "SELECT * FROM users WHERE id = ? AND deleted_at IS NULL AND status <> 'REMOVIDO' LIMIT 1",
                rowMapper, id).stream().findFirst();
    }

    /**
     * Retorna o instante de cadastro mais antigo de um participante não isento.
     * O resultado é usado como limite inicial do catch-up quando ainda não há
     * nenhum fechamento registrado.
     */
    public Optional<String> findEarliestNonExemptStudentCreatedAt() {
        String createdAt = jdbcTemplate.queryForObject("""
                SELECT MIN(created_at)
                  FROM users
                 WHERE is_challenge_exempt = 0
                   AND deleted_at IS NULL
                """, String.class);
        return Optional.ofNullable(createdAt);
    }

    /**
     * Busca alunos ativos que já existiam no instante de corte do dia fechado.
     * O corte é a meia-noite seguinte em America/Sao_Paulo, convertido para UTC.
     */
    public List<UserAccount> findActiveChallengeStudentsCreatedOnOrBefore(String cutoffEndOfDayUtcIso) {
        return jdbcTemplate.query("""
                SELECT *
                  FROM users
                 WHERE role = 'STUDENT'
                   AND is_challenge_exempt = 0
                   AND status = 'ATIVO'
                   AND deleted_at IS NULL
                   AND created_at < ?
                 ORDER BY id ASC
                """, rowMapper, cutoffEndOfDayUtcIso);
    }

    public int updateAfterDailyClosing(Long userId, int balanceMinutes, int blockCards, String status,
            String eliminatedAt, String nextBlockGrantDate, String updatedAtIso) {
        return jdbcTemplate.update("""
                UPDATE users
                   SET balance_minutes = ?,
                       block_cards = ?,
                       status = ?,
                       eliminated_at = ?,
                       next_block_grant_date = ?,
                       updated_at = ?
                 WHERE id = ? AND deleted_at IS NULL
                """, balanceMinutes, blockCards, status, eliminatedAt, nextBlockGrantDate, updatedAtIso, userId);
    }

    /** Alunos ativos e não isentos, na ordem do ranking de banco de horas. */
    public List<ChallengeStudentRanking> findActiveChallengeStudentsForRanking() {
        return jdbcTemplate.query("""
                SELECT id, display_name, balance_minutes, block_cards
                  FROM users
                 WHERE role = 'STUDENT'
                   AND is_challenge_exempt = 0
                   AND status = 'ATIVO'
                   AND deleted_at IS NULL
                 ORDER BY balance_minutes DESC, block_cards DESC, display_name COLLATE NOCASE ASC
                """, (rs, rowNumber) -> new ChallengeStudentRanking(
                rs.getLong("id"),
                rs.getString("display_name"),
                rs.getInt("balance_minutes"),
                rs.getInt("block_cards")));
    }

    /** Alunos eliminados e não removidos, da eliminação mais recente para a mais antiga. */
    public List<EliminatedChallengeStudent> findEliminatedChallengeStudents() {
        return jdbcTemplate.query("""
                SELECT id, display_name, eliminated_at, balance_minutes
                  FROM users
                 WHERE role = 'STUDENT'
                   AND is_challenge_exempt = 0
                   AND status = 'ELIMINADO'
                   AND deleted_at IS NULL
                 ORDER BY eliminated_at DESC, display_name COLLATE NOCASE ASC
                """, (rs, rowNumber) -> new EliminatedChallengeStudent(
                rs.getLong("id"),
                rs.getString("display_name"),
                rs.getString("eliminated_at"),
                rs.getInt("balance_minutes")));
    }

    public boolean existsActiveByUsernameIgnoreCase(String username) {
        Integer exists = jdbcTemplate.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM users WHERE username = ? COLLATE NOCASE AND deleted_at IS NULL)",
                Integer.class, username);
        return exists != null && exists == 1;
    }

    public boolean existsActiveMaster() {
        Integer exists = jdbcTemplate.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM users WHERE role = 'MASTER' AND status = 'ATIVO' AND deleted_at IS NULL)",
                Integer.class);
        return exists != null && exists == 1;
    }

    public Optional<Long> findFirstActiveMasterId() {
        return jdbcTemplate.query(
                "SELECT id FROM users WHERE role = 'MASTER' AND status = 'ATIVO' AND deleted_at IS NULL ORDER BY id LIMIT 1",
                (rs, rowNumber) -> rs.getLong("id")).stream().findFirst();
    }

    public int updateBalanceMinutes(Long userId, int balanceMinutes, String updatedAt) {
        return jdbcTemplate.update(
                "UPDATE users SET balance_minutes = ?, updated_at = ? WHERE id = ? AND deleted_at IS NULL",
                balanceMinutes, updatedAt, userId);
    }

    public List<UserAccount> findAllActiveFiltered(String status, String search) {
        StringBuilder sql = new StringBuilder(
                "SELECT * FROM users WHERE deleted_at IS NULL AND status <> 'REMOVIDO'");
        List<Object> parameters = new ArrayList<>();
        if (status != null && !status.isBlank()) {
            sql.append(" AND status = ?");
            parameters.add(status.trim().toUpperCase());
        }
        if (search != null && !search.isBlank()) {
            sql.append(" AND (username LIKE ? COLLATE NOCASE OR display_name LIKE ? COLLATE NOCASE)");
            String pattern = "%" + search.trim() + "%";
            parameters.add(pattern);
            parameters.add(pattern);
        }
        sql.append(" ORDER BY CASE role WHEN 'MASTER' THEN 0 ELSE 1 END, display_name COLLATE NOCASE");
        return jdbcTemplate.query(sql.toString(), rowMapper, parameters.toArray());
    }

    public Long insert(String username, String displayName, String passwordHash, String role, String status,
            boolean challengeExempt, int balanceMinutes, int blockCards, String firstDeductionDate,
            String nextBlockGrantDate, String eliminatedAt, String createdAt, String updatedAt) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO users (
                    username, display_name, password_hash, role, status, is_challenge_exempt,
                    balance_minutes, block_cards, first_deduction_date, next_block_grant_date,
                    eliminated_at, created_at, updated_at, deleted_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NULL)
                RETURNING id
                """, Long.class,
                username, displayName, passwordHash, role, status, challengeExempt ? 1 : 0,
                balanceMinutes, blockCards, firstDeductionDate, nextBlockGrantDate,
                eliminatedAt, createdAt, updatedAt);
    }

    public int updateStatusAndBalance(Long userId, String status, int balanceMinutes, int blockCards,
            String firstDeductionDate, String nextBlockGrantDate, String eliminatedAt, String updatedAt) {
        return jdbcTemplate.update("""
                UPDATE users
                   SET status = ?, balance_minutes = ?, block_cards = ?, first_deduction_date = ?,
                       next_block_grant_date = ?, eliminated_at = ?, updated_at = ?
                 WHERE id = ? AND deleted_at IS NULL
                """, status, balanceMinutes, blockCards, firstDeductionDate,
                nextBlockGrantDate, eliminatedAt, updatedAt, userId);
    }

    public int updateBlockCards(Long userId, int blockCards, String updatedAt) {
        return jdbcTemplate.update(
                "UPDATE users SET block_cards = ?, updated_at = ? WHERE id = ? AND deleted_at IS NULL",
                blockCards, updatedAt, userId);
    }

    public int softDelete(Long userId, String deletedAt) {
        return jdbcTemplate.update("""
                UPDATE users
                   SET status = 'REMOVIDO', deleted_at = ?, updated_at = ?
                 WHERE id = ? AND deleted_at IS NULL
                """, deletedAt, deletedAt, userId);
    }

    public int closeActiveSessionByAdmin(Long userId, String endedAt) {
        return closeActiveSessionByAdmin(userId, endedAt, endedAt);
    }

    public int closeActiveSessionByAdmin(Long userId, String endedAt, String updatedAt) {
        return jdbcTemplate.update("""
                UPDATE study_sessions
                   SET status = 'FINALIZADA_ADMIN', ended_at = ?, last_checkpoint_at = ?, updated_at = ?
                 WHERE user_id = ? AND status = 'EM_ANDAMENTO'
                """, endedAt, endedAt, updatedAt, userId);
    }

    private UserAccount mapUser(ResultSet rs, int rowNumber) throws SQLException {
        String eliminated = rs.getString("eliminated_at");
        return new UserAccount(
                rs.getLong("id"),
                rs.getString("username"),
                rs.getString("display_name"),
                rs.getString("password_hash"),
                rs.getString("role"),
                rs.getString("status"),
                rs.getInt("is_challenge_exempt") == 1,
                rs.getInt("balance_minutes"),
                rs.getInt("block_cards"),
                java.time.LocalDate.parse(rs.getString("first_deduction_date")),
                java.time.LocalDate.parse(rs.getString("next_block_grant_date")),
                eliminated == null ? null : java.time.LocalDate.parse(eliminated),
                rs.getString("created_at"),
                rs.getString("updated_at"),
                rs.getString("deleted_at"));
    }
}
