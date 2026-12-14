package br.com.cuiudo.desafio.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicInteger;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import br.com.cuiudo.desafio.service.ChallengeDateUtils;

@SpringBootTest
@AutoConfigureMockMvc
class AuthenticationAndUserManagementIntegrationTest {

    private static final String JWT_SECRET = "c3ByaW50NC1sb2NhbC1kZXZlbG9wbWVudC1zZWNyZXQtMzItYnl0ZXM=";
    private static final Path TEST_DATABASE = createTemporaryDatabasePath();
    private static final AtomicInteger USER_SEQUENCE = new AtomicInteger();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private br.com.cuiudo.desafio.security.JwtTokenProvider jwtTokenProvider;

    @Autowired
    private ObjectMapper objectMapper;

    @DynamicPropertySource
    static void configureTestProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> "jdbc:sqlite:" + TEST_DATABASE);
        registry.add("ADMIN_DEFAULT_USERNAME", () -> "admin");
        registry.add("ADMIN_DEFAULT_PASSWORD", () -> "admin-test-pass");
        registry.add("JWT_SECRET", () -> JWT_SECRET);
        registry.add("JWT_EXPIRATION_MINUTES", () -> "480");
        registry.add("INTERNAL_SCHEDULER_TOKEN", () -> "internal-job-test-token-123456");
        registry.add("CORS_ALLOWED_ORIGINS", () -> "http://localhost:3000");
    }

    @Test
    void bootstrapCreatesMasterWithBcryptAndLoginIssuesValidJwt() throws Exception {
        String hash = jdbcTemplate.queryForObject(
                "SELECT password_hash FROM users WHERE username = 'admin' COLLATE NOCASE", String.class);

        assertThat(hash).startsWith("$2");
        assertThat(passwordEncoder.matches("admin-test-pass", hash)).isTrue();

        String masterToken = login("admin", "admin-test-pass");
        assertThat(masterToken.split("\\.")).hasSize(3);
        var claims = jwtTokenProvider.parseToken(masterToken);
        assertThat(claims.username()).isEqualTo("admin");
        assertThat(claims.role()).isEqualTo("MASTER");
        assertThat(claims.status()).isEqualTo("ATIVO");
        assertThat(claims.userId()).isPositive();

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"senha-errada\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.erro").value("CREDENCIAIS_INVALIDAS"));
    }

    @Test
    void registerCreatesStudentWithInitialBlockAndNextBusinessDay() throws Exception {
        String username = uniqueUsername("cadastro");
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"nomeExibicao\":\"Aluno de Teste\",\"password\":\"senha123\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value(username))
                .andReturn();

        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        long userId = response.get("id").asLong();
        var student = jdbcTemplate.queryForMap("SELECT * FROM users WHERE id = ?", userId);

        assertThat(student.get("role")).isEqualTo("STUDENT");
        assertThat(student.get("status")).isEqualTo("ATIVO");
        assertThat(((Number) student.get("balance_minutes")).intValue()).isZero();
        assertThat(((Number) student.get("block_cards")).intValue()).isEqualTo(1);
        assertThat(student.get("password_hash").toString()).startsWith("$2");
        assertThat(student.get("first_deduction_date").toString())
                .isEqualTo(ChallengeDateUtils.calculateNextBusinessDay(ChallengeDateUtils.todaySP()).toString());
        assertThat(student.get("next_block_grant_date").toString())
                .isEqualTo(ChallengeDateUtils.calculateNextBlockGrantDate(ChallengeDateUtils.todaySP()).toString());
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM block_card_ledger WHERE user_id = ? AND event_type = 'INITIAL_GRANT'",
                Integer.class, userId)).isEqualTo(1);
    }

    @Test
    void duplicateUsernameIsRejectedIgnoringCase() throws Exception {
        String username = uniqueUsername("duplicado");
        registerStudent(username);
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username.toUpperCase() + "\",\"nomeExibicao\":\"Outro Nome\",\"password\":\"senha123\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem").value("Este nome de usuário já está em uso."));
    }

    @Test
    void protectedRoutesRequireJwtAndAdminRoutesRequireMasterRole() throws Exception {
        mockMvc.perform(get("/api/v1/dashboard"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.erro").value("NAO_AUTENTICADO"));

        String studentUsername = uniqueUsername("aluno");
        registerStudent(studentUsername);
        String studentToken = login(studentUsername, "senha123");
        String masterToken = login("admin", "admin-test-pass");

        mockMvc.perform(get("/api/v1/dashboard").header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(studentUsername));
        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/auth/logout").header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/admin/users").header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.erro").value("ACESSO_NEGADO"));

        mockMvc.perform(get("/api/v1/admin/users").header("Authorization", "Bearer " + masterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].username").value("admin"));

        mockMvc.perform(get("/api/v1/health")).andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/internal/jobs/daily-closing"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/internal/jobs/daily-closing")
                        .header("X-Internal-Job-Token", "internal-job-test-token-123456"))
                .andExpect(status().isOk());

        mockMvc.perform(options("/api/v1/internal/jobs/daily-closing")
                        .header("Origin", "http://localhost:3000")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "Authorization"))
                .andExpect(status().is2xxSuccessful());
    }

    @Test
    void masterCanCreateGrantReactivateAndSoftDeleteStudent() throws Exception {
        String masterToken = login("admin", "admin-test-pass");
        String username = uniqueUsername("gestao");

        MvcResult createResult = mockMvc.perform(post("/api/v1/admin/users")
                        .header("Authorization", "Bearer " + masterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"nomeExibicao\":\"Aluno Gestão\",\"password\":\"senha123\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.perfil").value("STUDENT"))
                .andExpect(jsonPath("$.bloqueios").value(1))
                .andReturn();
        long userId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();
        String studentToken = login(username, "senha123");

        mockMvc.perform(post("/api/v1/admin/users/{userId}/blocks", userId)
                        .header("Authorization", "Bearer " + masterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantidade\":2,\"motivo\":\"Reconhecimento\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bloqueiosAtuais").value(3));

        String eliminationDate = ChallengeDateUtils.todaySP().toString();
        jdbcTemplate.update("UPDATE users SET status = 'ELIMINADO', balance_minutes = -120, eliminated_at = ? WHERE id = ?",
                eliminationDate, userId);

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"senha123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario.status").value("ELIMINADO"));

        mockMvc.perform(post("/api/v1/admin/users/{userId}/reactivate", userId)
                        .header("Authorization", "Bearer " + masterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bloqueiosExtras\":0,\"motivo\":\"Revisão administrativa\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario.status").value("ATIVO"))
                .andExpect(jsonPath("$.usuario.saldoMinutos").value(0))
                .andExpect(jsonPath("$.usuario.bloqueios").value(3));

        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM hour_ledger WHERE user_id = ? AND entry_type = 'ADMIN_REACTIVATION_RESET'",
                Integer.class, userId)).isEqualTo(1);

        mockMvc.perform(delete("/api/v1/admin/users/{userId}", userId)
                        .header("Authorization", "Bearer " + masterToken))
                .andExpect(status().isOk());

        assertThat(jdbcTemplate.queryForObject(
                "SELECT status FROM users WHERE id = ?", String.class, userId)).isEqualTo("REMOVIDO");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT deleted_at FROM users WHERE id = ?", String.class, userId)).isNotBlank();

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"senha123\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/dashboard").header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.erro").value("NAO_AUTENTICADO"));

        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM admin_adjustments WHERE target_user_id = ?",
                Integer.class, userId)).isEqualTo(4);
    }

    @Test
    void masterCannotRemoveOwnAccount() throws Exception {
        String masterToken = login("admin", "admin-test-pass");
        Long masterId = jdbcTemplate.queryForObject(
                "SELECT id FROM users WHERE username = 'admin' COLLATE NOCASE", Long.class);

        mockMvc.perform(delete("/api/v1/admin/users/{userId}", masterId)
                        .header("Authorization", "Bearer " + masterToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Você não pode remover sua própria conta."));
    }

    private String login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private void registerStudent(String username) throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"nomeExibicao\":\"Aluno de Teste\",\"password\":\"senha123\"}"))
                .andExpect(status().isCreated());
    }

    private static String uniqueUsername(String prefix) {
        return prefix + USER_SEQUENCE.incrementAndGet();
    }

    private static Path createTemporaryDatabasePath() {
        try {
            Path database = Files.createTempFile("cuiudo-auth-test-", ".db");
            database.toFile().deleteOnExit();
            return database;
        } catch (IOException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }
}
