package br.com.cuiudo.desafio.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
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
import org.springframework.boot.test.mock.mockito.MockBean;

import br.com.cuiudo.desafio.service.DailyClosingService;
import br.com.cuiudo.desafio.service.StudyTimeoutService;

/**
 * Integração dos fluxos administrativos de sessões, remoção de horas e auditoria.
 * O banco é SQLite temporário; os catch-ups são isolados para que os cenários
 * testem apenas os efeitos solicitados pela operação administrativa.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AdminHourRemovalIntegrationTest {

    private static final String JWT_SECRET = "c3ByaW50NC1sb2NhbC1kZXZlbG9wbWVudC1zZWNyZXQtMzItYnl0ZXM=";
    private static final Path TEST_DATABASE = createTemporaryDatabasePath();
    private static final AtomicInteger USER_SEQUENCE = new AtomicInteger();
    private static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private DailyClosingService dailyClosingService;

    @MockBean
    private StudyTimeoutService studyTimeoutService;

    @DynamicPropertySource
    static void configureTestProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> "jdbc:sqlite:" + TEST_DATABASE);
        registry.add("ADMIN_DEFAULT_USERNAME", () -> "admin");
        registry.add("ADMIN_DEFAULT_PASSWORD", () -> "admin-test-pass");
        registry.add("JWT_SECRET", () -> JWT_SECRET);
        registry.add("JWT_EXPIRATION_MINUTES", () -> "480");
        registry.add("INTERNAL_SCHEDULER_TOKEN", () -> "internal-job-test-token-sprint9");
        registry.add("CORS_ALLOWED_ORIGINS", () -> "http://localhost:3000");
    }

    @Test
    void studentCannotAccessAnyAdministrativeSessionOrAuditEndpoint() throws Exception {
        RegisteredStudent student = createStudent("bloqueio");
        String authorization = "Bearer " + student.token();
        String validBody = "{\"minutosMantidos\":0,\"motivo\":\"Teste de acesso\"}";

        mockMvc.perform(get("/api/v1/admin/sessions").header("Authorization", authorization))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/admin/sessions/999/force-stop")
                        .header("Authorization", authorization)
                        .contentType(MediaType.APPLICATION_JSON).content(validBody))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/admin/sessions/999/remove-hours")
                        .header("Authorization", authorization)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"minutosRemover\":1,\"motivo\":\"Teste de acesso\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/audit-logs").header("Authorization", authorization))
                .andExpect(status().isForbidden());
    }

    @Test
    void masterForceStopsActiveSessionAndCreditsOnlyTheKeptMinutes() throws Exception {
        RegisteredStudent student = createStudent("encerrar");
        long contentId = contentId("AOC");
        Instant startedAt = Instant.now().minusSeconds(75 * 60L).truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
        long sessionId = createSession(student.userId(), contentId, startedAt, startedAt,
                null, "EM_ANDAMENTO", 0, 0);

        mockMvc.perform(post("/api/v1/admin/sessions/{sessionId}/force-stop", sessionId)
                        .header("Authorization", "Bearer " + masterToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"minutosMantidos\":30,\"motivo\":\"Aluno esqueceu a sessão aberta\"}"))
                .andExpect(status().isOk());

        assertThat(scalarString("SELECT status FROM study_sessions WHERE id = ?", sessionId))
                .isEqualTo("FINALIZADA_ADMIN");
        assertThat(scalarInt("SELECT balance_minutes FROM users WHERE id = ?", student.userId())).isEqualTo(30);
        assertThat(scalarInt("SELECT COALESCE(SUM(credited_minutes - removed_minutes), 0) "
                + "FROM study_session_daily_slices WHERE session_id = ?", sessionId)).isEqualTo(30);
        assertThat(scalarInt("SELECT COALESCE(SUM(delta_minutes), 0) FROM hour_ledger "
                + "WHERE session_id = ? AND entry_type = 'STUDY_CREDIT'", sessionId)).isEqualTo(30);
        assertThat(scalarInt("SELECT COUNT(*) FROM admin_adjustments "
                + "WHERE session_id = ? AND action_type = 'FORCE_STOP_SESSION'", sessionId)).isEqualTo(1);

        MvcResult dashboard = mockMvc.perform(get("/api/v1/dashboard")
                        .header("Authorization", "Bearer " + student.token()))
                .andExpect(status().isOk()).andReturn();
        JsonNode dashboardJson = objectMapper.readTree(dashboard.getResponse().getContentAsString());
        assertThat(dashboardJson.get("alunosOnline").toString()).doesNotContain(student.displayName());
    }

    @Test
    void forceStopRejectsMinutesAboveElapsedTime() throws Exception {
        RegisteredStudent student = createStudent("teto");
        Instant startedAt = Instant.now().minusSeconds(20 * 60L).truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
        long sessionId = createSession(student.userId(), contentId("AOC"), startedAt, startedAt,
                null, "EM_ANDAMENTO", 0, 0);

        mockMvc.perform(post("/api/v1/admin/sessions/{sessionId}/force-stop", sessionId)
                        .header("Authorization", "Bearer " + masterToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"minutosMantidos\":60,\"motivo\":\"Ajuste de sessão\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value(
                        org.hamcrest.Matchers.containsString("não podem ultrapassar o tempo decorrido")));
    }

    @Test
    void forceStopReversesMinutesAlreadyCreditedAtMidnightCheckpoint() throws Exception {
        RegisteredStudent student = createStudent("checkpoint");
        long contentId = contentId("ALC");
        Instant startedAt = Instant.parse("2026-12-11T02:10:00Z"); // 23h10 em America/Sao_Paulo no dia 10.
        Instant checkpointAt = Instant.parse("2026-12-11T03:00:00Z"); // 00h00 local no dia 11.
        long sessionId = createSession(student.userId(), contentId, startedAt, checkpointAt,
                null, "EM_ANDAMENTO", 50, 0);
        insertSlice(sessionId, student.userId(), contentId, "2026-12-10", 50, 0);
        setBalance(student.userId(), 50);

        mockMvc.perform(post("/api/v1/admin/sessions/{sessionId}/force-stop", sessionId)
                        .header("Authorization", "Bearer " + masterToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"minutosMantidos\":20,\"motivo\":\"Correção do checkpoint\"}"))
                .andExpect(status().isOk());

        assertThat(scalarString("SELECT status FROM study_sessions WHERE id = ?", sessionId))
                .isEqualTo("FINALIZADA_ADMIN");
        assertThat(scalarInt("SELECT total_credited_minutes - removed_minutes "
                + "FROM study_sessions WHERE id = ?", sessionId)).isEqualTo(20);
        assertThat(scalarInt("SELECT balance_minutes FROM users WHERE id = ?", student.userId())).isEqualTo(20);
        assertThat(scalarInt("SELECT removed_minutes FROM study_session_daily_slices WHERE session_id = ?", sessionId))
                .isEqualTo(30);
        assertThat(scalarInt("SELECT delta_minutes FROM hour_ledger "
                + "WHERE session_id = ? AND entry_type = 'ADMIN_HOUR_REMOVAL'", sessionId)).isEqualTo(-30);
    }

    @Test
    void removeHoursUpdatesBalanceTopContentAndRejectsExcessRemoval() throws Exception {
        RegisteredStudent student = createStudent("remocao");
        long contentId = contentId("AOC");
        Instant now = Instant.now().truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
        long sessionId = createSession(student.userId(), contentId, now.minusSeconds(90 * 60L), now,
                now, "FINALIZADA_MANUAL", 90, 0);
        insertSlice(sessionId, student.userId(), contentId, LocalDate.now(SAO_PAULO).toString(), 90, 0);
        setBalance(student.userId(), 90);

        mockMvc.perform(post("/api/v1/admin/sessions/{sessionId}/remove-hours", sessionId)
                        .header("Authorization", "Bearer " + masterToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"minutosRemover\":40,\"motivo\":\"Correção de lançamento indevido\"}"))
                .andExpect(status().isOk());

        assertThat(scalarInt("SELECT removed_minutes FROM study_sessions WHERE id = ?", sessionId)).isEqualTo(40);
        assertThat(scalarInt("SELECT balance_minutes FROM users WHERE id = ?", student.userId())).isEqualTo(50);
        assertThat(scalarInt("SELECT SUM(credited_minutes - removed_minutes) "
                + "FROM study_session_daily_slices WHERE session_id = ?", sessionId)).isEqualTo(50);
        assertThat(scalarString("SELECT status FROM study_sessions WHERE id = ?", sessionId))
                .isEqualTo("AJUSTADA_ADMIN");
        assertThat(scalarInt("SELECT minutes_delta FROM admin_adjustments "
                + "WHERE session_id = ? AND action_type = 'REMOVE_HOURS'", sessionId)).isEqualTo(-40);
        mockMvc.perform(get("/api/v1/dashboard").header("Authorization", "Bearer " + student.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.topConteudos[0].tempoFormatado").value("0h 50min"));

        mockMvc.perform(post("/api/v1/admin/sessions/{sessionId}/remove-hours", sessionId)
                        .header("Authorization", "Bearer " + masterToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"minutosRemover\":60,\"motivo\":\"Remoção acima do disponível\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void removalConsumesNewestDailySliceBeforeOlderSlice() throws Exception {
        RegisteredStudent student = createStudent("fatias");
        long contentId = contentId("ASDL");
        Instant startedAt = Instant.parse("2026-12-11T02:30:00Z"); // 23h30 local no dia 10.
        Instant endedAt = Instant.parse("2026-12-11T03:40:00Z"); // 00h40 local no dia 11.
        long sessionId = createSession(student.userId(), contentId, startedAt, endedAt,
                endedAt, "FINALIZADA_MANUAL", 70, 0);
        insertSlice(sessionId, student.userId(), contentId, "2026-12-10", 40, 0);
        insertSlice(sessionId, student.userId(), contentId, "2026-12-11", 30, 0);
        setBalance(student.userId(), 70);

        mockMvc.perform(post("/api/v1/admin/sessions/{sessionId}/remove-hours", sessionId)
                        .header("Authorization", "Bearer " + masterToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"minutosRemover\":45,\"motivo\":\"Ajuste entre dias\"}"))
                .andExpect(status().isOk());

        assertThat(scalarInt("SELECT removed_minutes FROM study_session_daily_slices "
                + "WHERE session_id = ? AND reference_date = '2026-12-11'", sessionId)).isEqualTo(30);
        assertThat(scalarInt("SELECT removed_minutes FROM study_session_daily_slices "
                + "WHERE session_id = ? AND reference_date = '2026-12-10'", sessionId)).isEqualTo(15);
        assertThat(scalarInt("SELECT credited_minutes - removed_minutes FROM study_session_daily_slices "
                + "WHERE session_id = ? AND reference_date = '2026-12-10'", sessionId)).isEqualTo(25);
    }

    @Test
    void removalUpdatesClosedCalendarWithoutRetroactivePenaltyCascade() throws Exception {
        RegisteredStudent student = createStudent("calendario");
        long contentId = contentId("ALC");
        String closedDate = "2026-12-16";
        Instant startedAt = Instant.parse("2026-12-16T13:00:00Z");
        Instant endedAt = Instant.parse("2026-12-16T15:00:00Z");
        long sessionId = createSession(student.userId(), contentId, startedAt, endedAt,
                endedAt, "FINALIZADA_MANUAL", 120, 0);
        insertSlice(sessionId, student.userId(), contentId, closedDate, 120, 0);
        setBalance(student.userId(), 0);
        jdbcTemplate.update("""
                INSERT INTO daily_calendar_status (
                    user_id, reference_date, studied_net_minutes, deducted_minutes,
                    block_consumed, calendar_status, closing_balance_minutes, closed_at
                ) VALUES (?, ?, 120, 0, 0, 'VERDE', 0, ?)
                """, student.userId(), closedDate, endedAt.toString());
        int cardsBefore = scalarInt("SELECT block_cards FROM users WHERE id = ?", student.userId());
        int blockLedgerBefore = scalarInt("SELECT COUNT(*) FROM block_card_ledger WHERE user_id = ?", student.userId());

        mockMvc.perform(post("/api/v1/admin/sessions/{sessionId}/remove-hours", sessionId)
                        .header("Authorization", "Bearer " + masterToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"minutosRemover\":30,\"motivo\":\"Correção do calendário\"}"))
                .andExpect(status().isOk());

        assertThat(scalarInt("SELECT studied_net_minutes FROM daily_calendar_status "
                + "WHERE user_id = ? AND reference_date = ?", student.userId(), closedDate)).isEqualTo(90);
        assertThat(scalarString("SELECT calendar_status FROM daily_calendar_status "
                + "WHERE user_id = ? AND reference_date = ?", student.userId(), closedDate)).isEqualTo("AMARELO");
        assertThat(scalarInt("SELECT balance_minutes FROM users WHERE id = ?", student.userId())).isEqualTo(-30);
        assertThat(scalarString("SELECT status FROM users WHERE id = ?", student.userId())).isEqualTo("ATIVO");
        assertThat(scalarInt("SELECT block_cards FROM users WHERE id = ?", student.userId())).isEqualTo(cardsBefore);
        assertThat(scalarInt("SELECT COUNT(*) FROM block_card_ledger WHERE user_id = ?", student.userId()))
                .isEqualTo(blockLedgerBefore);
    }

    @Test
    void auditEndpointReturnsPersistedActionsOrderedAndPaginated() throws Exception {
        RegisteredStudent student = createStudent("auditoria");
        long adminId = scalarLong("SELECT id FROM users WHERE username = 'admin' COLLATE NOCASE");
        jdbcTemplate.update("""
                INSERT INTO admin_adjustments (
                    admin_user_id, target_user_id, action_type, session_id, content_id,
                    minutes_delta, cards_delta, reason, created_at
                ) VALUES (?, ?, 'CREATE_USER', NULL, NULL, 0, 0, ?, ?)
                """, adminId, student.userId(), "Registro anterior", "2098-01-01T10:00:00Z");
        jdbcTemplate.update("""
                INSERT INTO admin_adjustments (
                    admin_user_id, target_user_id, action_type, session_id, content_id,
                    minutes_delta, cards_delta, reason, created_at
                ) VALUES (?, ?, 'REMOVE_HOURS', NULL, NULL, -15, 0, ?, ?)
                """, adminId, student.userId(), "Registro mais recente", "2099-01-01T10:00:00Z");

        MvcResult result = mockMvc.perform(get("/api/v1/admin/audit-logs")
                        .param("page", "0").param("size", "2")
                        .header("Authorization", "Bearer " + masterToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].tipoAcao").value("REMOVE_HOURS"))
                .andExpect(jsonPath("$[0].adminNome").value("Administrador Master"))
                .andExpect(jsonPath("$[0].usuarioAlvoNome").value(student.displayName()))
                .andExpect(jsonPath("$[1].tipoAcao").value("CREATE_USER"))
                .andReturn();
        JsonNode logs = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(logs.size()).isEqualTo(2);
    }

    private RegisteredStudent createStudent(String prefix) throws Exception {
        String username = prefix + USER_SEQUENCE.incrementAndGet();
        String displayName = "Aluno " + username;
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"nomeExibicao\":\""
                                + displayName + "\",\"password\":\"senha123\"}"))
                .andExpect(status().isCreated());
        long userId = scalarLong("SELECT id FROM users WHERE username = ? COLLATE NOCASE", username);
        return new RegisteredStudent(userId, username, displayName, login(username, "senha123"));
    }

    private String masterToken() throws Exception {
        return login("admin", "admin-test-pass");
    }

    private String login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()).andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private long contentId(String contentName) {
        return scalarLong("SELECT id FROM contents WHERE name = ? COLLATE NOCASE AND is_active = 1", contentName);
    }

    private long createSession(long userId, long contentId, Instant startedAt, Instant checkpointAt,
            Instant endedAt, String status, int creditedMinutes, int removedMinutes) {
        Instant createdAt = startedAt;
        return jdbcTemplate.queryForObject("""
                INSERT INTO study_sessions (
                    user_id, content_id, started_at, last_checkpoint_at, ended_at, status,
                    total_credited_minutes, removed_minutes, timeout_notified, created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 0, ?, ?)
                RETURNING id
                """, Long.class, userId, contentId, startedAt.toString(), checkpointAt.toString(),
                endedAt == null ? null : endedAt.toString(), status, creditedMinutes, removedMinutes,
                createdAt.toString(), createdAt.toString());
    }

    private void insertSlice(long sessionId, long userId, long contentId, String referenceDate,
            int creditedMinutes, int removedMinutes) {
        String now = Instant.now().toString();
        jdbcTemplate.update("""
                INSERT INTO study_session_daily_slices (
                    session_id, user_id, content_id, reference_date,
                    credited_minutes, removed_minutes, created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, sessionId, userId, contentId, referenceDate,
                creditedMinutes, removedMinutes, now, now);
    }

    private void setBalance(long userId, int balanceMinutes) {
        jdbcTemplate.update("UPDATE users SET balance_minutes = ? WHERE id = ?", balanceMinutes, userId);
    }

    private int scalarInt(String sql, Object... arguments) {
        Integer value = jdbcTemplate.queryForObject(sql, Integer.class, arguments);
        return value == null ? 0 : value;
    }

    private long scalarLong(String sql, Object... arguments) {
        Long value = jdbcTemplate.queryForObject(sql, Long.class, arguments);
        return value == null ? 0L : value;
    }

    private String scalarString(String sql, Object... arguments) {
        return jdbcTemplate.queryForObject(sql, String.class, arguments);
    }

    private static Path createTemporaryDatabasePath() {
        try {
            Path database = Files.createTempFile("cuiudo-admin-hours-test-", ".db");
            database.toFile().deleteOnExit();
            return database;
        } catch (IOException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    private record RegisteredStudent(long userId, String username, String displayName, String token) {
    }
}
