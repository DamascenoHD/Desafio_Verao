package br.com.cuiudo.desafio.study;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.atomic.AtomicInteger;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import br.com.cuiudo.desafio.service.StudyTimeoutService;

@SpringBootTest
@AutoConfigureMockMvc
class StudyTimeoutIntegrationTest {

    private static final String JWT_SECRET = "c3ByaW50NC1sb2NhbC1kZXZlbG9wbWVudC1zZWNyZXQtMzItYnl0ZXM=";
    private static final Path TEST_DATABASE = createTemporaryDatabasePath();
    private static final AtomicInteger USER_SEQUENCE = new AtomicInteger();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private StudyTimeoutService studyTimeoutService;

    @DynamicPropertySource
    static void configureTestProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> "jdbc:sqlite:" + TEST_DATABASE);
        registry.add("ADMIN_DEFAULT_USERNAME", () -> "admin");
        registry.add("ADMIN_DEFAULT_PASSWORD", () -> "admin-test-pass");
        registry.add("JWT_SECRET", () -> JWT_SECRET);
        registry.add("JWT_EXPIRATION_MINUTES", () -> "480");
        registry.add("INTERNAL_SCHEDULER_TOKEN", () -> "internal-job-test-token-sprint7");
        registry.add("CORS_ALLOWED_ORIGINS", () -> "http://localhost:3000");
        registry.add("app.study.max-session-minutes", () -> "120");
        registry.add("app.study.timeout-check-ms", () -> "30000");
        registry.add("app.study.scheduling-enabled", () -> "false");
    }

    @Test
    void expiresAfterTwoHoursAndCreditsExactlyOneHundredTwentyMinutes() throws Exception {
        RegisteredUser student = createStudent("exato");
        long sessionId = startStudy(student.token(), contentId("AOC"));
        Instant startedAt = Instant.now().truncatedTo(ChronoUnit.SECONDS).minus(125, ChronoUnit.MINUTES);
        setSessionStart(sessionId, startedAt);

        assertThat(studyTimeoutService.processExpiredSessions()).isEqualTo(1);

        assertThat(sessionStatus(sessionId)).isEqualTo("FINALIZADA_TIMEOUT_2H");
        assertThat(sessionTimestamp(sessionId, "ended_at")).isEqualTo(startedAt.plus(120, ChronoUnit.MINUTES).toString());
        assertThat(sessionInteger(sessionId, "total_credited_minutes")).isEqualTo(120);
        assertThat(sessionInteger(sessionId, "timeout_notified")).isZero();
        assertThat(userBalance(student.userId())).isEqualTo(120);
        assertThat(ledgerCount(student.userId(), sessionId)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT credited_minutes FROM study_session_daily_slices WHERE session_id = ?",
                Integer.class, sessionId)).isEqualTo(120);
    }

    @Test
    void processingTheSameExpiredSessionAgainDoesNotCreditOrCreateDuplicateLedgerEntries() throws Exception {
        RegisteredUser student = createStudent("idempotente");
        long sessionId = startStudy(student.token(), contentId("ASDL"));
        setSessionStart(sessionId, Instant.now().truncatedTo(ChronoUnit.SECONDS).minus(130, ChronoUnit.MINUTES));

        assertThat(studyTimeoutService.processExpiredSessions()).isEqualTo(1);
        int balanceAfterFirstRun = userBalance(student.userId());
        int ledgerAfterFirstRun = ledgerCount(student.userId(), sessionId);

        assertThat(studyTimeoutService.processExpiredSessions()).isZero();
        assertThat(userBalance(student.userId())).isEqualTo(balanceAfterFirstRun);
        assertThat(ledgerCount(student.userId(), sessionId)).isEqualTo(ledgerAfterFirstRun);
        assertThat(balanceAfterFirstRun).isEqualTo(120);
        assertThat(ledgerAfterFirstRun).isEqualTo(1);
    }

    @Test
    void splitsTimeoutCreditAsOneHundredNineteenAndOneMinuteAtSaoPauloMidnight() throws Exception {
        RegisteredUser student = createStudent("meianoite");
        long sessionId = startStudy(student.token(), contentId("ALC"));
        Instant startedAt = OffsetDateTime.parse("2026-12-10T22:00:30-03:00").toInstant();
        setSessionStart(sessionId, startedAt);

        assertThat(studyTimeoutService.processExpiredSessions()).isEqualTo(1);

        assertThat(jdbcTemplate.queryForObject("""
                SELECT credited_minutes FROM study_session_daily_slices
                 WHERE session_id = ? AND reference_date = '2026-12-10'
                """, Integer.class, sessionId)).isEqualTo(119);
        assertThat(jdbcTemplate.queryForObject("""
                SELECT credited_minutes FROM study_session_daily_slices
                 WHERE session_id = ? AND reference_date = '2026-12-11'
                """, Integer.class, sessionId)).isEqualTo(1);
        assertThat(userBalance(student.userId())).isEqualTo(120);
        assertThat(ledgerCount(student.userId(), sessionId)).isEqualTo(2);
        assertThat(sessionTimestamp(sessionId, "ended_at")).isEqualTo(startedAt.plus(120, ChronoUnit.MINUTES).toString());
    }

    @Test
    void dashboardLazyCatchUpRemovesExpiredSessionAndReturnsPendingAlert() throws Exception {
        RegisteredUser student = createStudent("dashboard");
        long sessionId = startStudy(student.token(), contentId("AOC"));
        setSessionStart(sessionId, Instant.now().truncatedTo(ChronoUnit.SECONDS).minus(130, ChronoUnit.MINUTES));

        MvcResult result = mockMvc.perform(get("/api/v1/dashboard")
                        .header("Authorization", "Bearer " + student.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sessaoAtiva").value(nullValue()))
                .andExpect(jsonPath("$.usuario.saldoMinutos").value(120))
                .andExpect(jsonPath("$.alertaTimeoutPendente.sessaoId").value(sessionId))
                .andExpect(jsonPath("$.alertaTimeoutPendente.conteudoNome").value("AOC"))
                .andExpect(jsonPath("$.alertaTimeoutPendente.minutosCreditados").value(120))
                .andReturn();

        JsonNode online = objectMapper.readTree(result.getResponse().getContentAsString()).get("alunosOnline");
        assertThat(online.toString()).doesNotContain(student.displayName());
        assertThat(sessionStatus(sessionId)).isEqualTo("FINALIZADA_TIMEOUT_2H");
    }

    @Test
    void timeoutAcknowledgementIsOwnerOnlyAndRemovesThePendingDashboardAlert() throws Exception {
        RegisteredUser owner = createStudent("ackdono");
        RegisteredUser other = createStudent("ackoutro");
        long sessionId = startStudy(owner.token(), contentId("ASDL"));
        setSessionStart(sessionId, Instant.now().truncatedTo(ChronoUnit.SECONDS).minus(130, ChronoUnit.MINUTES));
        assertThat(studyTimeoutService.processExpiredSessions()).isEqualTo(1);

        mockMvc.perform(post("/api/v1/studies/{sessionId}/ack-timeout", sessionId)
                        .header("Authorization", "Bearer " + other.token()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensagem").value(
                        "Você não possui permissão para confirmar o alerta desta sessão."));

        mockMvc.perform(post("/api/v1/studies/{sessionId}/ack-timeout", sessionId)
                        .header("Authorization", "Bearer " + owner.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensagem").value("Aviso de encerramento confirmado com sucesso."));

        mockMvc.perform(get("/api/v1/dashboard").header("Authorization", "Bearer " + owner.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alertaTimeoutPendente").value(nullValue()));
        assertThat(sessionInteger(sessionId, "timeout_notified")).isEqualTo(1);
    }

    @Test
    void startRequestCatchesUpExpiredSessionBeforeCreatingANewOne() throws Exception {
        RegisteredUser student = createStudent("novasessao");
        long expiredSessionId = startStudy(student.token(), contentId("AOC"));
        setSessionStart(expiredSessionId, Instant.now().truncatedTo(ChronoUnit.SECONDS).minus(130, ChronoUnit.MINUTES));

        MvcResult result = mockMvc.perform(post("/api/v1/studies/start")
                        .header("Authorization", "Bearer " + student.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contentId\":" + contentId("ASDL") + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.conteudoNome").value("ASDL"))
                .andReturn();
        long newSessionId = objectMapper.readTree(result.getResponse().getContentAsString()).get("sessaoId").asLong();

        assertThat(newSessionId).isNotEqualTo(expiredSessionId);
        assertThat(sessionStatus(expiredSessionId)).isEqualTo("FINALIZADA_TIMEOUT_2H");
        assertThat(sessionStatus(newSessionId)).isEqualTo("EM_ANDAMENTO");
        assertThat(userBalance(student.userId())).isEqualTo(120);
    }

    @Test
    void sessionWithOneHundredNineteenMinutesRemainsActive() throws Exception {
        RegisteredUser student = createStudent("naovenceu");
        long sessionId = startStudy(student.token(), contentId("ALC"));
        setSessionStart(sessionId, Instant.now().truncatedTo(ChronoUnit.SECONDS).minus(119, ChronoUnit.MINUTES));

        assertThat(studyTimeoutService.processExpiredSessions()).isZero();
        assertThat(sessionStatus(sessionId)).isEqualTo("EM_ANDAMENTO");
        assertThat(userBalance(student.userId())).isZero();
        assertThat(ledgerCount(student.userId(), sessionId)).isZero();
    }

    private RegisteredUser createStudent(String prefix) throws Exception {
        String username = "t7" + prefix + USER_SEQUENCE.incrementAndGet();
        String displayName = "Aluno " + username;
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"nomeExibicao\":\"" + displayName
                                + "\",\"password\":\"senha123\"}"))
                .andExpect(status().isCreated());
        Long userId = jdbcTemplate.queryForObject(
                "SELECT id FROM users WHERE username = ? COLLATE NOCASE AND deleted_at IS NULL",
                Long.class, username);
        return new RegisteredUser(userId, username, displayName, login(username, "senha123"));
    }

    private long startStudy(String token, long contentId) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/studies/start")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contentId\":" + contentId + "}"))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("sessaoId").asLong();
    }

    private void setSessionStart(long sessionId, Instant startedAt) {
        jdbcTemplate.update("""
                UPDATE study_sessions
                   SET started_at = ?, last_checkpoint_at = ?, updated_at = ?
                 WHERE id = ?
                """, startedAt.toString(), startedAt.toString(), Instant.now().truncatedTo(ChronoUnit.SECONDS).toString(),
                sessionId);
    }

    private long contentId(String name) {
        return jdbcTemplate.queryForObject(
                "SELECT id FROM contents WHERE name = ? COLLATE NOCASE AND is_active = 1",
                Long.class, name);
    }

    private String sessionStatus(long sessionId) {
        return jdbcTemplate.queryForObject(
                "SELECT status FROM study_sessions WHERE id = ?", String.class, sessionId);
    }

    private String sessionTimestamp(long sessionId, String column) {
        if (!column.equals("ended_at")) throw new IllegalArgumentException("Coluna não permitida.");
        return jdbcTemplate.queryForObject(
                "SELECT ended_at FROM study_sessions WHERE id = ?", String.class, sessionId);
    }

    private int sessionInteger(long sessionId, String column) {
        if (!column.equals("total_credited_minutes") && !column.equals("timeout_notified")) {
            throw new IllegalArgumentException("Coluna não permitida.");
        }
        return jdbcTemplate.queryForObject(
                "SELECT " + column + " FROM study_sessions WHERE id = ?", Integer.class, sessionId);
    }

    private int userBalance(long userId) {
        return jdbcTemplate.queryForObject(
                "SELECT balance_minutes FROM users WHERE id = ?", Integer.class, userId);
    }

    private int ledgerCount(long userId, long sessionId) {
        return jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM hour_ledger
                 WHERE user_id = ? AND session_id = ? AND entry_type = 'STUDY_CREDIT'
                """, Integer.class, userId, sessionId);
    }

    private String login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private static Path createTemporaryDatabasePath() {
        try {
            Path path = Files.createTempFile("cuiudo-study-timeout-integration-", ".db");
            Files.deleteIfExists(path);
            return path;
        } catch (IOException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    private record RegisteredUser(Long userId, String username, String displayName, String token) {
    }
}
