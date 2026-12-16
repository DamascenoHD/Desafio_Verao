package br.com.cuiudo.desafio.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import br.com.cuiudo.desafio.domain.CalendarStatusEntry;

@Repository
public class CalendarRepository {

    private final JdbcTemplate jdbcTemplate;
    private final RowMapper<CalendarStatusEntry> rowMapper = this::mapEntry;

    public CalendarRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<CalendarStatusEntry> findClosedDaysByUserAndMonth(
            Long userId, String monthStart, String monthEnd) {
        return jdbcTemplate.query("""
                SELECT
                    reference_date,
                    studied_net_minutes,
                    deducted_minutes,
                    block_consumed,
                    calendar_status,
                    closing_balance_minutes
                FROM daily_calendar_status
                WHERE user_id = ?
                  AND reference_date BETWEEN ? AND ?
                ORDER BY reference_date ASC
                """, rowMapper, userId, monthStart, monthEnd);
    }

    private CalendarStatusEntry mapEntry(ResultSet resultSet, int rowNumber) throws SQLException {
        return new CalendarStatusEntry(
                LocalDate.parse(resultSet.getString("reference_date")),
                resultSet.getInt("studied_net_minutes"),
                resultSet.getInt("deducted_minutes"),
                resultSet.getInt("block_consumed") == 1,
                resultSet.getString("calendar_status"),
                resultSet.getInt("closing_balance_minutes"));
    }
}
