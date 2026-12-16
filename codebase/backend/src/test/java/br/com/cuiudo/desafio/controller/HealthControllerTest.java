package br.com.cuiudo.desafio.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class HealthControllerTest {

    private static final String JWT_SECRET =
            "c3ByaW50NC1sb2NhbC1kZXZlbG9wbWVudC1zZWNyZXQtMzItYnl0ZXM=";
    private static final Path TEST_DATABASE = createTemporaryDatabasePath();

    @Autowired
    private MockMvc mockMvc;

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> "jdbc:sqlite:" + TEST_DATABASE);
        registry.add("JWT_SECRET", () -> JWT_SECRET);
        registry.add("ADMIN_DEFAULT_USERNAME", () -> "health-test-admin");
        registry.add("ADMIN_DEFAULT_PASSWORD", () -> "health-test-password");
        registry.add("INTERNAL_SCHEDULER_TOKEN", () -> "health-test-internal-token-123456");
    }

    @Test
    void deveRetornarDisponivelQuandoSQLiteResponderSelectUm() throws Exception {
        mockMvc.perform(get("/api/v1/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DISPONIVEL"))
                .andExpect(jsonPath("$.bancoDados").value("OK"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    private static Path createTemporaryDatabasePath() {
        try {
            Path database = Files.createTempFile("cuiudo-health-test-", ".db");
            database.toFile().deleteOnExit();
            return database;
        } catch (IOException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }
}
