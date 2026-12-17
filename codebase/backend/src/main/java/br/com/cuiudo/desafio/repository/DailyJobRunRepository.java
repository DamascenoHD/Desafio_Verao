package br.com.cuiudo.desafio.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class DailyJobRunRepository {

    private final JdbcTemplate jdbcTemplate;

    public DailyJobRunRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public String findLastClosedDate() {
        return jdbcTemplate.queryForObject("""
                SELECT MAX(reference_date)
                  FROM daily_job_runs
                 WHERE status = 'CONCLUIDO'
                """, String.class);
    }

    public boolean isDateClosed(String referenceDate) {
        Integer count = jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                  FROM daily_job_runs
                 WHERE reference_date = ?
                   AND status = 'CONCLUIDO'
                """, Integer.class, referenceDate);
        return count != null && count > 0;
    }

    public void recordCompletedRun(String referenceDate, String executedAtIso, int processedUsers) {
        jdbcTemplate.update("""
                INSERT INTO daily_job_runs (reference_date, executed_at, processed_users, status)
                VALUES (?, ?, ?, 'CONCLUIDO')
                """, referenceDate, executedAtIso, processedUsers);
    }
}