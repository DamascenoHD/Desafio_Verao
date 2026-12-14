package br.com.cuiudo.desafio.repository;

import java.util.Objects;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class LedgerRepository {

    private final JdbcTemplate jdbcTemplate;

    public LedgerRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void insertHourEntry(long userId, String referenceDate, String entryType, int deltaMinutes,
            int balanceAfterMinutes, Long sessionId, Long adminAdjustmentId, String description, String createdAt) {
        jdbcTemplate.update("""
                INSERT INTO hour_ledger (
                    user_id, reference_date, entry_type, delta_minutes, balance_after_minutes,
                    session_id, admin_adjustment_id, description, created_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, userId, referenceDate, entryType, deltaMinutes, balanceAfterMinutes,
                sessionId, adminAdjustmentId, description, createdAt);
    }

    public void insertBlockCardEntry(long userId, String referenceDate, String eventType, int deltaCards,
            int balanceAfterCards, Long adminAdjustmentId, String description, String createdAt) {
        jdbcTemplate.update("""
                INSERT INTO block_card_ledger (
                    user_id, reference_date, event_type, delta_cards, balance_after_cards,
                    admin_adjustment_id, description, created_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, userId, referenceDate, eventType, deltaCards, balanceAfterCards,
                adminAdjustmentId, description, createdAt);
    }
}
