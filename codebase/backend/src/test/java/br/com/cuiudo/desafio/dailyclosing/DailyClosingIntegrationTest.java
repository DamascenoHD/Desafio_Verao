package br.com.cuiudo.desafio.dailyclosing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.context.annotation.Primary;

import br.com.cuiudo.desafio.service.ChallengeDateUtils;
import br.com.cuiudo.desafio.service.DailyClosingService;

@SpringBootTest
@AutoConfigureMockMvc
@Import(DailyClosingIntegrationTest.FixedClockConfiguration.class)
class DailyClosingIntegrationTest {

    private static final ZoneId OFFICIAL_ZONE = ZoneId.of("America/Sao_Paulo");
    private static final String JWT_SECRET = "c3ByaW50NC1sb2NhbC1kZXZlbG9wbWVudC1zZWNyZXQtMzItYnl0ZXM=";
    private static final String INTERNAL_TOKEN = "internal-job-test-token-sprint8";
    private static final Path TEST_DATABASE = createTemporaryDatabasePath();
    private static final AtomicInteger USER_SEQUENCE = new AtomicInteger();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private DailyClosingService dailyClosingService;

    @Autowired
    private MutableTestClock clock;

    @DynamicPropertySource
    static void configureTestProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> "jdbc:sqlite:" + TEST_DATABASE);
        registry.add("ADMIN_DEFAULT_USERNAME", () -> "admin");
        registry.add("ADMIN_DEFAULT_PASSWORD", () -> "admin-test-pass");
        registry.add("JWT_SECRET", () -> JWT_SECRET);
        registry.add("JWT_EXPIRATION_MINUTES", () -> "480");
        registry.add("INTERNAL_SCHEDULER_TOKEN", () -> INTERNAL_TOKEN);
        registry.add("CORS_ALLOWED_ORIGINS", () -> "http://localhost:3000");
        registry.add("app.study.max-session-minutes", () -> "120");
        registry.add("app.study.timeout-check-ms", () -> "30000");
        registry.add("app.study.scheduling-enabled", () -> "false");
        registry.add("app.jobs.run-catchup-on-startup", () -> "false");
    }

    @BeforeEach
    void resetDatabaseAndClock() {
        clock.setInstant(Instant.parse("2026-12-16T03:00:05Z"));
        jdbcTemplate.update("DELETE FROM daily_calendar_status");
        jdbcTemplate.update("DELETE FROM daily_job_runs");
        jdbcTemplate.update("DELETE FROM hour_ledger");
        jdbcTemplate.update("DELETE FROM block_card_ledger");
        jdbcTemplate.update("DELETE FROM study_session_daily_slices");
        jdbcTemplate.update("DELETE FROM study_sessions");
        jdbcTemplate.update("DELETE FROM admin_adjustments");
        jdbcTemplate.update("DELETE FROM users WHERE role = 'STUDENT'");
        dailyClosingService.invalidateCache();
    }

    @Test
    void closesWeekdayAsGreenWhenTheTwoHourGoalWasStudied() {
        LocalDate date = LocalDate.of(2026, 12, 14); // segunda-feira
        setClockAfterClosingDate(date);
        long userId = createStudent("verde", date, date, 120, 1, date.plusDays(30));
        addFinishedStudy(userId, date, 120);
        markPreviousDateClosed(date);

        assertThat(dailyClosingService.runPendingDailyClosingsForced()).containsExactly(date.toString());

        assertThat(userBalance(userId)).isZero();
        assertThat(userBlocks(userId)).isEqualTo(1);
        assertThat(calendarStatus(userId, date)).isEqualTo("VERDE");
        assertThat(calendarInteger(userId, date, "deducted_minutes")).isEqualTo(120);
        assertThat(calendarInteger(userId, date, "closing_balance_minutes")).isZero();
    }

    @Test
    void closesWeekdayAsYellowWhenThePriorHourBankCoversTheDeduction() {
        LocalDate date = LocalDate.of(2026, 12, 15); // terça-feira
        setClockAfterClosingDate(date);
        long userId = createStudent("amarelo", date, date, 240, 1, date.plusDays(30));
        markPreviousDateClosed(date);

        dailyClosingService.runPendingDailyClosingsForced();

        assertThat(userBalance(userId)).isEqualTo(120);
        assertThat(userBlocks(userId)).isEqualTo(1);
        assertThat(calendarStatus(userId, date)).isEqualTo("AMARELO");
        assertThat(calendarInteger(userId, date, "studied_net_minutes")).isZero();
        assertThat(calendarInteger(userId, date, "deducted_minutes")).isEqualTo(120);
    }

    @Test
    void consumesOneBlockAndCompensatesAnExactNegativeTwoHourBalance() {
        LocalDate date = LocalDate.of(2026, 12, 16); // quarta-feira
        setClockAfterClosingDate(date);
        long userId = createStudent("bloqueioexato", date, date, 0, 1, date.plusDays(30));
        markPreviousDateClosed(date);

        dailyClosingService.runPendingDailyClosingsForced();

        assertThat(userBalance(userId)).isZero();
        assertThat(userBlocks(userId)).isZero();
        assertThat(userStatus(userId)).isEqualTo("ATIVO");
        assertThat(calendarStatus(userId, date)).isEqualTo("VERMELHO");
        assertThat(calendarInteger(userId, date, "block_consumed")).isEqualTo(1);
        assertThat(ledgerCount(userId, "BLOCK_CARD_COMPENSATION")).isEqualTo(1);
        assertThat(ledgerDelta(userId, "BLOCK_CARD_COMPENSATION")).isEqualTo(120);
    }

    @Test
    void consumesOneBlockAndCompensatesOnlyThePartialNegativeBalance() {
        LocalDate date = LocalDate.of(2026, 12, 17); // quinta-feira
        setClockAfterClosingDate(date);
        long userId = createStudent("bloqueioparcial", date, date, 75, 1, date.plusDays(30));
        addFinishedStudy(userId, date, 75);
        markPreviousDateClosed(date);

        dailyClosingService.runPendingDailyClosingsForced();

        assertThat(userBalance(userId)).isZero();
        assertThat(userBlocks(userId)).isZero();
        assertThat(calendarStatus(userId, date)).isEqualTo("VERMELHO");
        assertThat(calendarInteger(userId, date, "block_consumed")).isEqualTo(1);
        assertThat(ledgerDelta(userId, "BLOCK_CARD_COMPENSATION")).isEqualTo(45);
    }

    @Test
    void eliminatesStudentWithoutAvailableBlocksButKeepsLoginAvailable() throws Exception {
        LocalDate date = LocalDate.of(2026, 12, 18); // sexta-feira
        setClockAfterClosingDate(date);
        long userId = createStudent("eliminado", date, date, 0, 0, date.plusDays(30));
        long inconsistentSessionId = addActiveSession(userId, date.atTime(23, 59, 59));
        markPreviousDateClosed(date);
        String studentUsername = username(userId);
        String token = login(studentUsername, "senha123");

        mockMvc.perform(get("/api/v1/dashboard")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario.status").value("ELIMINADO"))
                .andExpect(jsonPath("$.calendario.dias[17].status").value("CAVEIRA"))
                .andExpect(jsonPath("$.calendario.dias[18].status").value("NEUTRO"));

        assertThat(userStatus(userId)).isEqualTo("ELIMINADO");
        assertThat(userBalance(userId)).isEqualTo(-120);
        assertThat(eliminatedAt(userId)).isEqualTo(date.toString());
        assertThat(calendarStatus(userId, date)).isEqualTo("CAVEIRA");
        assertThat(calendarInteger(userId, date, "block_consumed")).isZero();
        assertThat(sessionStatus(inconsistentSessionId)).isEqualTo("FINALIZADA_ADMIN");

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + studentUsername + "\",\"password\":\"senha123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario.status").value("ELIMINADO"));
        mockMvc.perform(post("/api/v1/studies/start")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contentId\":" + contentId() + "}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void weekendHasNoDeductionAndSundayCanStillBeGreen() {
        LocalDate saturday = LocalDate.of(2026, 12, 19);
        LocalDate sunday = saturday.plusDays(1);
        setClockAfterClosingDate(sunday);
        long userId = createStudent("fimdesemana", saturday, saturday.minusDays(1), 130, 0,
                saturday.plusDays(30));
        addFinishedStudy(userId, sunday, 120);
        addFinishedStudy(userId, sunday, 10);
        markPreviousDateClosed(saturday);

        var closedDates = dailyClosingService.runPendingDailyClosingsForced();

        assertThat(closedDates).containsExactly(saturday.toString(), sunday.toString());
        assertThat(calendarStatus(userId, saturday)).isEqualTo("NEUTRO");
        assertThat(calendarInteger(userId, saturday, "deducted_minutes")).isZero();
        assertThat(calendarStatus(userId, sunday)).isEqualTo("VERDE");
        assertThat(calendarInteger(userId, sunday, "deducted_minutes")).isZero();
        assertThat(calendarInteger(userId, sunday, "studied_net_minutes")).isEqualTo(130);
        assertThat(userBalance(userId)).isEqualTo(130);
        assertThat(userStatus(userId)).isEqualTo("ATIVO");
    }

    @Test
    void signupDayIsExemptAndFirstDeductionOccursOnTheNextBusinessDay() {
        LocalDate friday = LocalDate.of(2026, 12, 11);
        LocalDate monday = LocalDate.of(2026, 12, 14);
        setClockAfterClosingDate(monday);
        long userId = createStudent("cadastrosexta", friday, monday, 0, 1, friday.plusDays(30));

        var closedDates = dailyClosingService.runPendingDailyClosingsForced();

        assertThat(closedDates).containsExactly(
                friday.toString(), friday.plusDays(1).toString(), friday.plusDays(2).toString(), monday.toString());
        assertThat(calendarStatus(userId, friday)).isEqualTo("NEUTRO");
        assertThat(calendarInteger(userId, friday, "deducted_minutes")).isZero();
        assertThat(ledgerCountForDate(userId, "DAILY_DEDUCTION", friday)).isZero();
        assertThat(calendarStatus(userId, friday.plusDays(1))).isEqualTo("NEUTRO");
        assertThat(calendarStatus(userId, friday.plusDays(2))).isEqualTo("NEUTRO");
        assertThat(calendarStatus(userId, monday)).isEqualTo("VERMELHO");
        assertThat(calendarInteger(userId, monday, "deducted_minutes")).isEqualTo(120);
        assertThat(userBalance(userId)).isZero();
        assertThat(userBlocks(userId)).isZero();
    }

    @Test
    void grantsThirtyDayBlockBeforeDeductionAndCanUseItOnTheSameDay() {
        LocalDate grantDate = LocalDate.of(2026, 12, 15);
        setClockAfterClosingDate(grantDate);
        long userId = createStudent("ciclobloqueio", grantDate.minusDays(30), grantDate, 0, 1, grantDate);
        markPreviousDateClosed(grantDate);

        dailyClosingService.runPendingDailyClosingsForced();

        assertThat(userBlocks(userId)).isEqualTo(1);
        assertThat(userBalance(userId)).isZero();
        assertThat(calendarStatus(userId, grantDate)).isEqualTo("VERMELHO");
        assertThat(blockLedgerCount(userId, "CYCLE_30_DAYS_GRANT")).isEqualTo(1);
        assertThat(blockLedgerCount(userId, "AUTO_CONSUME")).isEqualTo(1);
        assertThat(blockLedgerBalanceAfter(userId, "CYCLE_30_DAYS_GRANT")).isEqualTo(2);
        assertThat(nextBlockGrantDate(userId)).isEqualTo(grantDate.plusDays(30).toString());
    }

    @Test
    void checkpointsAnActiveSessionAcrossMidnightWithoutEndingIt() {
        LocalDate date = LocalDate.of(2026, 12, 15); // terça-feira
        setClockAfterClosingDate(date);
        long userId = createStudent("viradadia", date, date, 80, 1, date.plusDays(30));
        long sessionId = addActiveSession(userId, date.atTime(23, 20));
        markPreviousDateClosed(date);

        dailyClosingService.runPendingDailyClosingsForced();

        assertThat(sessionStatus(sessionId)).isEqualTo("EM_ANDAMENTO");
        assertThat(sessionInteger(sessionId, "total_credited_minutes")).isEqualTo(40);
        assertThat(sessionTimestamp(sessionId, "last_checkpoint_at"))
                .isEqualTo(date.plusDays(1).atStartOfDay(OFFICIAL_ZONE).toInstant().toString());
        assertThat(sliceMinutes(sessionId, date)).isEqualTo(40);
        assertThat(userBalance(userId)).isZero();
        assertThat(calendarStatus(userId, date)).isEqualTo("AMARELO");
        assertThat(calendarInteger(userId, date, "studied_net_minutes")).isEqualTo(40);
        assertThat(userBlocks(userId)).isEqualTo(1);
    }

    @Test
    void internalEndpointRequiresTokenAndIsIdempotentAcrossRepeatedCalls() throws Exception {
        LocalDate date = LocalDate.of(2026, 12, 15);
        setClockAfterClosingDate(date);
        long userId = createStudent("endpoint", date, date, 0, 1, date.plusDays(30));
        markPreviousDateClosed(date);

        mockMvc.perform(post("/api/v1/internal/jobs/daily-closing"))
                .andExpect(status().isUnauthorized());

        MvcResult firstResult = mockMvc.perform(post("/api/v1/internal/jobs/daily-closing")
                        .header("X-Internal-Job-Token", INTERNAL_TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.diasFechados[0]").value(date.toString()))
                .andReturn();
        JsonNode firstResponse = objectMapper.readTree(firstResult.getResponse().getContentAsString());
        assertThat(firstResponse.get("diasFechados").size()).isEqualTo(1);

        mockMvc.perform(post("/api/v1/internal/jobs/daily-closing")
                        .header("X-Internal-Job-Token", INTERNAL_TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.diasFechados").isEmpty())
                .andExpect(jsonPath("$.mensagem").value("Nenhum dia pendente para fechamento."));

        assertThat(userBalance(userId)).isZero();
        assertThat(ledgerCount(userId, "DAILY_DEDUCTION")).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM daily_job_runs WHERE reference_date = ? AND status = 'CONCLUIDO'",
                Integer.class, date.toString())).isEqualTo(1);
    }

    @Test
    void reactivatesAnEliminatedStudentAndAllowsAStudySessionAgain() throws Exception {
        LocalDate date = LocalDate.of(2026, 12, 15);
        setClockAfterClosingDate(date);
        long userId = createStudent("reativar", date, date, 0, 0, date.plusDays(30));
        markPreviousDateClosed(date);
        String studentUsername = username(userId);
        String studentToken = login(studentUsername, "senha123");

        dailyClosingService.runPendingDailyClosingsForced();

        assertThat(userStatus(userId)).isEqualTo("ELIMINADO");
        assertThat(userBalance(userId)).isEqualTo(-120);
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + studentUsername + "\",\"password\":\"senha123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario.status").value("ELIMINADO"));

        mockMvc.perform(post("/api/v1/studies/start")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contentId\":" + contentId() + "}"))
                .andExpect(status().isForbidden());

        String masterToken = login("admin", "admin-test-pass");
        mockMvc.perform(post("/api/v1/admin/users/{userId}/reactivate", userId)
                        .header("Authorization", "Bearer " + masterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bloqueiosExtras\":0,\"motivo\":\"Validação da Sprint 8\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario.status").value("ATIVO"))
                .andExpect(jsonPath("$.usuario.saldoMinutos").value(0));

        assertThat(userBalance(userId)).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT first_deduction_date FROM users WHERE id = ?", String.class, userId))
                .isEqualTo(ChallengeDateUtils.calculateNextBusinessDay(ChallengeDateUtils.todaySP()).toString());

        mockMvc.perform(post("/api/v1/studies/start")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contentId\":" + contentId() + "}"))
                .andExpect(status().isCreated());
        assertThat(sessionCount(userId, "EM_ANDAMENTO")).isEqualTo(1);
    }

    private String username(long userId) {
        return jdbcTemplate.queryForObject(
                "SELECT username FROM users WHERE id = ?", String.class, userId);
    }

    private long createStudent(String prefix, LocalDate createdDate, LocalDate firstDeductionDate,
            int balanceMinutes, int blocks, LocalDate nextGrantDate) {
        String username = "student" + USER_SEQUENCE.incrementAndGet();
        String createdAt = createdDate.atTime(12, 0).atZone(OFFICIAL_ZONE).toInstant().toString();
        String now = Instant.now().truncatedTo(ChronoUnit.SECONDS).toString();
        Long userId = jdbcTemplate.queryForObject("""
                INSERT INTO users (
                    username, display_name, password_hash, role, status, is_challenge_exempt,
                    balance_minutes, block_cards, first_deduction_date, next_block_grant_date,
                    eliminated_at, created_at, updated_at, deleted_at
                ) VALUES (?, ?, ?, 'STUDENT', 'ATIVO', 0, ?, ?, ?, ?, NULL, ?, ?, NULL)
                RETURNING id
                """, Long.class,
                username, prefix + " test", passwordEncoder.encode("senha123"),
                balanceMinutes, blocks, firstDeductionDate.toString(), nextGrantDate.toString(), createdAt, createdAt);
        jdbcTemplate.update("""
                INSERT INTO block_card_ledger (
                    user_id, reference_date, event_type, delta_cards,
                    balance_after_cards, admin_adjustment_id, description, created_at
                ) VALUES (?, ?, 'INITIAL_GRANT', ?, ?, NULL, 'Bloqueio inicial do aluno de teste', ?)
                """, userId, createdDate.toString(), blocks, blocks, now);
        return userId;
    }

    private void addFinishedStudy(long userId, LocalDate date, int minutes) {
        Long contentId = contentId();
        Instant startedAt = date.atTime(10, 0).atZone(OFFICIAL_ZONE).toInstant();
        Instant endedAt = startedAt.plus(minutes, ChronoUnit.MINUTES);
        String now = Instant.now().truncatedTo(ChronoUnit.SECONDS).toString();
        Long sessionId = jdbcTemplate.queryForObject("""
                INSERT INTO study_sessions (
                    user_id, content_id, started_at, last_checkpoint_at, ended_at,
                    status, total_credited_minutes, removed_minutes, timeout_notified, created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, 'FINALIZADA_MANUAL', ?, 0, 0, ?, ?)
                RETURNING id
                """, Long.class, userId, contentId, startedAt.toString(), endedAt.toString(),
                endedAt.toString(), minutes, now, now);
        jdbcTemplate.update("""
                INSERT INTO study_session_daily_slices (
                    session_id, user_id, content_id, reference_date,
                    credited_minutes, removed_minutes, created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, 0, ?, ?)
                """, sessionId, userId, contentId, date.toString(), minutes, now, now);
    }

    private long addActiveSession(long userId, LocalDateTime startedAtLocal) {
        Long contentId = contentId();
        String startedAt = startedAtLocal.atZone(OFFICIAL_ZONE).toInstant().toString();
        Long sessionId = jdbcTemplate.queryForObject("""
                INSERT INTO study_sessions (
                    user_id, content_id, started_at, last_checkpoint_at, ended_at,
                    status, total_credited_minutes, removed_minutes, timeout_notified, created_at, updated_at
                ) VALUES (?, ?, ?, ?, NULL, 'EM_ANDAMENTO', 0, 0, 0, ?, ?)
                RETURNING id
                """, Long.class, userId, contentId, startedAt, startedAt, startedAt, startedAt);
        return sessionId;
    }

    private void markPreviousDateClosed(LocalDate date) {
        LocalDate previousDate = date.minusDays(1);
        dailyClosingService.invalidateCache();
        jdbcTemplate.update("""
                INSERT INTO daily_job_runs (reference_date, executed_at, processed_users, status)
                VALUES (?, ?, 0, 'CONCLUIDO')
                """, previousDate.toString(), clock.instant().truncatedTo(ChronoUnit.SECONDS).toString());
    }

    private void setClockAfterClosingDate(LocalDate date) {
        clock.setInstant(date.plusDays(1).atTime(0, 0, 5).atZone(OFFICIAL_ZONE).toInstant());
    }

    private String login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private long contentId() {
        return jdbcTemplate.queryForObject(
                "SELECT id FROM contents WHERE is_active = 1 ORDER BY id LIMIT 1", Long.class);
    }

    private int userBalance(long userId) {
        return jdbcTemplate.queryForObject("SELECT balance_minutes FROM users WHERE id = ?", Integer.class, userId);
    }

    private int userBlocks(long userId) {
        return jdbcTemplate.queryForObject("SELECT block_cards FROM users WHERE id = ?", Integer.class, userId);
    }

    private String userStatus(long userId) {
        return jdbcTemplate.queryForObject("SELECT status FROM users WHERE id = ?", String.class, userId);
    }

    private String eliminatedAt(long userId) {
        return jdbcTemplate.queryForObject("SELECT eliminated_at FROM users WHERE id = ?", String.class, userId);
    }

    private String nextBlockGrantDate(long userId) {
        return jdbcTemplate.queryForObject(
                "SELECT next_block_grant_date FROM users WHERE id = ?", String.class, userId);
    }

    private String calendarStatus(long userId, LocalDate date) {
        return jdbcTemplate.queryForObject("""
                SELECT calendar_status FROM daily_calendar_status
                 WHERE user_id = ? AND reference_date = ?
                """, String.class, userId, date.toString());
    }

    private int calendarInteger(long userId, LocalDate date, String column) {
        if (!ListOfCalendarColumns.ALLOWED.contains(column)) {
            throw new IllegalArgumentException("Coluna de calendário não permitida: " + column);
        }
        return jdbcTemplate.queryForObject(
                "SELECT " + column + " FROM daily_calendar_status WHERE user_id = ? AND reference_date = ?",
                Integer.class, userId, date.toString());
    }

    private int ledgerCount(long userId, String entryType) {
        return jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM hour_ledger WHERE user_id = ? AND entry_type = ?
                """, Integer.class, userId, entryType);
    }

    private int ledgerCountForDate(long userId, String entryType, LocalDate date) {
        return jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM hour_ledger
                 WHERE user_id = ? AND entry_type = ? AND reference_date = ?
                """, Integer.class, userId, entryType, date.toString());
    }

    private int ledgerDelta(long userId, String entryType) {
        return jdbcTemplate.queryForObject("""
                SELECT delta_minutes FROM hour_ledger
                 WHERE user_id = ? AND entry_type = ? ORDER BY id DESC LIMIT 1
                """, Integer.class, userId, entryType);
    }

    private int blockLedgerCount(long userId, String eventType) {
        return jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM block_card_ledger WHERE user_id = ? AND event_type = ?
                """, Integer.class, userId, eventType);
    }

    private int blockLedgerBalanceAfter(long userId, String eventType) {
        return jdbcTemplate.queryForObject("""
                SELECT balance_after_cards FROM block_card_ledger
                 WHERE user_id = ? AND event_type = ? ORDER BY id DESC LIMIT 1
                """, Integer.class, userId, eventType);
    }

    private String sessionStatus(long sessionId) {
        return jdbcTemplate.queryForObject(
                "SELECT status FROM study_sessions WHERE id = ?", String.class, sessionId);
    }

    private int sessionInteger(long sessionId, String column) {
        if (!"total_credited_minutes".equals(column)) {
            throw new IllegalArgumentException("Coluna de sessão não permitida: " + column);
        }
        return jdbcTemplate.queryForObject(
                "SELECT " + column + " FROM study_sessions WHERE id = ?", Integer.class, sessionId);
    }

    private String sessionTimestamp(long sessionId, String column) {
        if (!"last_checkpoint_at".equals(column)) {
            throw new IllegalArgumentException("Coluna de sessão não permitida: " + column);
        }
        return jdbcTemplate.queryForObject(
                "SELECT " + column + " FROM study_sessions WHERE id = ?", String.class, sessionId);
    }

    private int sliceMinutes(long sessionId, LocalDate date) {
        return jdbcTemplate.queryForObject("""
                SELECT credited_minutes FROM study_session_daily_slices
                 WHERE session_id = ? AND reference_date = ?
                """, Integer.class, sessionId, date.toString());
    }

    private int sessionCount(long userId, String status) {
        return jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM study_sessions WHERE user_id = ? AND status = ?
                """, Integer.class, userId, status);
    }

    private static Path createTemporaryDatabasePath() {
        try {
            Path database = Files.createTempFile("cuiudo-daily-closing-test-", ".db");
            database.toFile().deleteOnExit();
            return database;
        } catch (IOException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    private static final class ListOfCalendarColumns {
        private static final java.util.Set<String> ALLOWED = java.util.Set.of(
                "studied_net_minutes", "deducted_minutes", "block_consumed", "closing_balance_minutes");
    }

    @TestConfiguration
    static class FixedClockConfiguration {
        @Bean
        @Primary
        MutableTestClock dailyClosingTestClock() {
            return new MutableTestClock(Instant.parse("2026-12-16T03:00:05Z"), ZoneId.of("UTC"));
        }
    }

    static final class MutableTestClock extends Clock {
        private final AtomicReference<Instant> instant;
        private final ZoneId zone;

        MutableTestClock(Instant initialInstant, ZoneId zone) {
            this(new AtomicReference<>(initialInstant), zone);
        }

        private MutableTestClock(AtomicReference<Instant> instant, ZoneId zone) {
            this.instant = instant;
            this.zone = zone;
        }

        void setInstant(Instant nextInstant) {
            instant.set(nextInstant);
        }

        @Override
        public ZoneId getZone() {
            return zone;
        }

        @Override
        public Clock withZone(ZoneId nextZone) {
            return new MutableTestClock(instant, nextZone);
        }

        @Override
        public Instant instant() {
            return instant.get();
        }
    }
}
