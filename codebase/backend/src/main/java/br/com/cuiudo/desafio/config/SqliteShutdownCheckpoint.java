package br.com.cuiudo.desafio.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import jakarta.annotation.PreDestroy;

@Component
public class SqliteShutdownCheckpoint {

    private static final Logger LOGGER = LoggerFactory.getLogger(SqliteShutdownCheckpoint.class);
    private final JdbcTemplate jdbcTemplate;

    public SqliteShutdownCheckpoint(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @PreDestroy
    public void checkpointOnShutdown() {
        try {
            jdbcTemplate.execute("PRAGMA wal_checkpoint(TRUNCATE)");
            LOGGER.info("Checkpoint TRUNCATE do WAL SQLite concluído; encerramento limpo do banco.");
        } catch (Exception exception) {
            LOGGER.warn("Não foi possível concluir o checkpoint do WAL SQLite durante o encerramento.", exception);
        }
    }
}
