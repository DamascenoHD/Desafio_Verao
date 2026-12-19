package br.com.cuiudo.desafio.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class VaultSnapshotIntegrationTest {

    private static final String TEST_TOKEN = "internal-job-test-token-123456";
    private static final Path TEST_DIRECTORY = createTemporaryDirectory();
    private static final Path TEST_DATABASE = TEST_DIRECTORY.resolve("vault-test.db");
    private static final Path APP_TEMP_DIRECTORY = TEST_DIRECTORY.resolve("app-tmp");

    @Autowired
    private MockMvc mockMvc;

    @DynamicPropertySource
    static void configureTestProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> "jdbc:sqlite:" + TEST_DATABASE);
        registry.add("ADMIN_DEFAULT_USERNAME", () -> "admin");
        registry.add("ADMIN_DEFAULT_PASSWORD", () -> "admin-test-pass");
        registry.add("JWT_SECRET", () -> "c3ByaW50NC1sb2NhbC1kZXZlbG9wbWVudC1zZWNyZXQtMzItYnl0ZXM=");
        registry.add("JWT_EXPIRATION_MINUTES", () -> "480");
        registry.add("INTERNAL_SCHEDULER_TOKEN", () -> TEST_TOKEN);
        registry.add("CORS_ALLOWED_ORIGINS", () -> "http://localhost:3000");
        registry.add("VAULT_ENABLED", () -> "false");
        registry.add("APP_TEMP_DIR", () -> APP_TEMP_DIRECTORY.toString());
    }

    @BeforeAll
    static void createAppTempDirectory() throws Exception {
        Files.createDirectories(APP_TEMP_DIRECTORY);
    }

    @AfterAll
    static void removeTestFiles() throws Exception {
        if (Files.exists(TEST_DIRECTORY)) {
            try (var paths = Files.walk(TEST_DIRECTORY)) {
                paths.sorted(Comparator.reverseOrder()).forEach(path -> {
                    try {
                        Files.deleteIfExists(path);
                    } catch (Exception exception) {
                        throw new IllegalStateException("Não foi possível limpar os arquivos do teste.", exception);
                    }
                });
            }
        }
    }

    @Test
    void endpointRequiresInternalJobToken() throws Exception {
        mockMvc.perform(post("/api/v1/internal/jobs/vault-snapshot"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void validTokenCreatesConsistentSnapshotHashAndRemovesTemporaryFile() throws Exception {
        mockMvc.perform(post("/api/v1/internal/jobs/vault-snapshot")
                        .header("X-Internal-Job-Token", TEST_TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.integridade").value("ok"))
                .andExpect(jsonPath("$.sha256").value(org.hamcrest.Matchers.matchesPattern("^[0-9a-f]{64}$")))
                .andExpect(jsonPath("$.arquivo")
                        .value(org.hamcrest.Matchers.matchesPattern(
                                "^snapshots/[0-9]{4}/[0-9]{2}/cuiudo-vault-[0-9]{8}-[0-9]{6}Z\\.db$")));

        try (var files = Files.list(APP_TEMP_DIRECTORY)) {
            assertThat(files).isEmpty();
        }
    }

    private static Path createTemporaryDirectory() {
        try {
            return Files.createTempDirectory("cuiudo-vault-snapshot-test-");
        } catch (Exception exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }
}
