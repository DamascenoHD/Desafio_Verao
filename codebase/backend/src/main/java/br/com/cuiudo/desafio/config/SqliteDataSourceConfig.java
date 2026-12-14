package br.com.cuiudo.desafio.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;

import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.sqlite.SQLiteDataSource;

@Configuration
public class SqliteDataSourceConfig {

    private static final Logger LOGGER = LoggerFactory.getLogger(SqliteDataSourceConfig.class);
    private static final String JDBC_PREFIX = "jdbc:sqlite:";

    @Bean
    @Primary
    public DataSource dataSource(@Value("${spring.datasource.url}") String jdbcUrl) throws IOException {
        if (!jdbcUrl.startsWith(JDBC_PREFIX)) {
            throw new IllegalArgumentException("A URL do banco deve utilizar o driver SQLite (jdbc:sqlite:).");
        }

        String databasePath = jdbcUrl.substring(JDBC_PREFIX.length());
        if (!databasePath.equals(":memory:") && !databasePath.startsWith("file:")) {
            Path file = Path.of(databasePath).toAbsolutePath().normalize();
            Path parent = file.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
        }

        SQLiteDataSource dataSource = new SQLiteDataSource();
        dataSource.setUrl(jdbcUrl);
        dataSource.setEnforceForeignKeys(true);
        dataSource.setJournalMode("WAL");
        dataSource.setSynchronous("NORMAL");
        dataSource.setBusyTimeout(5_000);
        dataSource.setGetGeneratedKeys(true);

        // Abre uma conexão inicial para materializar o arquivo e confirmar os pragmas.
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
            statement.execute("PRAGMA journal_mode = WAL");
            statement.execute("PRAGMA synchronous = NORMAL");
            statement.execute("PRAGMA busy_timeout = 5000");
            LOGGER.info("SQLite inicializado com WAL, foreign_keys, synchronous=NORMAL e busy_timeout=5000.");
        } catch (Exception exception) {
            throw new IllegalStateException("Não foi possível inicializar a conexão SQLite e seus pragmas.", exception);
        }

        return dataSource;
    }
}
