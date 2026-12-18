package br.com.cuiudo.desafio.dashboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;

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
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** Integração das três tabelas comunitárias servidas pelo dashboard. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(HomeCommunityTablesIntegrationTest.FixedClockConfiguration.class)
class HomeCommunityTablesIntegrationTest {

    private static final String JWT_SECRET = "c3ByaW50NC1sb2NhbC1kZXZlbG9wbWVudC1zZWNyZXQtMzItYnl0ZXM=";
    private static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");
    private static final Instant FIXED_NOW = LocalDate.now(SAO_PAULO)
            .atTime(0, 45).atZone(SAO_PAULO).toInstant();
    private static final Path TEST_DATABASE = createTemporaryDatabasePath();
    private static final AtomicInteger USER_SEQUENCE = new AtomicInteger();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @DynamicPropertySource
    static void configureTestProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> "jdbc:sqlite:" + TEST_DATABASE);
        registry.add("ADMIN_DEFAULT_USERNAME", () -> "admin");
        registry.add("ADMIN_DEFAULT_PASSWORD", () -> "admin-test-pass");
        registry.add("JWT_SECRET", () -> JWT_SECRET);
        registry.add("JWT_EXPIRATION_MINUTES", () -> "480");
        registry.add("INTERNAL_SCHEDULER_TOKEN", () -> "internal-job-test-token-sprint9-5");
        registry.add("CORS_ALLOWED_ORIGINS", () -> "http://localhost:3000");
    }

    @BeforeEach
    void clearScenarioData() {
        jdbcTemplate.update("DELETE FROM hour_ledger");
        jdbcTemplate.update("DELETE FROM block_card_ledger");
        jdbcTemplate.update("DELETE FROM admin_adjustments");
        jdbcTemplate.update("DELETE FROM study_session_daily_slices");
        jdbcTemplate.update("DELETE FROM daily_calendar_status");
        jdbcTemplate.update("DELETE FROM study_sessions");
        jdbcTemplate.update("DELETE FROM daily_job_runs");
        jdbcTemplate.update("DELETE FROM users WHERE role = 'STUDENT'");
    }

    @Test
    void masterIsExcludedFromAllTablesButCanViewCommunityData() throws Exception {
        long masterId = scalarLong("SELECT id FROM users WHERE username = 'admin' COLLATE NOCASE");
        long contentId = contentId("AOC");
        createFinishedStudy(masterId, contentId, today(), 120);
        jdbcTemplate.update("UPDATE users SET balance_minutes = 480 WHERE id = ?", masterId);

        RegisteredStudent active = createStudent("masteractive");
        createFinishedStudy(active.userId(), contentId, today(), 120);
        setBalanceAndBlocks(active.userId(), 300, 2);

        RegisteredStudent eliminated = createStudent("mastereliminated");
        markEliminated(eliminated.userId(), today(), -120);

        JsonNode dashboard = dashboard(masterToken());
        assertThat(indexOfUser(dashboard.get("cuiudosMetaHoje"), masterId)).isEqualTo(-1);
        assertThat(indexOfUser(dashboard.get("rankingBancoHoras"), masterId)).isEqualTo(-1);
        assertThat(indexOfUser(dashboard.get("cuiudosFracotes"), masterId)).isEqualTo(-1);
        assertThat(indexOfUser(dashboard.get("cuiudosMetaHoje"), active.userId())).isGreaterThanOrEqualTo(0);
        assertThat(indexOfUser(dashboard.get("rankingBancoHoras"), active.userId())).isGreaterThanOrEqualTo(0);
        assertThat(indexOfUser(dashboard.get("cuiudosFracotes"), eliminated.userId())).isGreaterThanOrEqualTo(0);
        assertThat(scalarInt("SELECT balance_minutes FROM users WHERE id = ?", masterId)).isEqualTo(480);
        assertThat(scalarInt("SELECT COUNT(*) FROM study_session_daily_slices WHERE user_id = ?", masterId))
                .isEqualTo(1);
    }

    @Test
    void dailyGoalCombinesFinalizedMinutesAndActiveSessionAndOrdersByTotal() throws Exception {
        long contentId = contentId("ASDL");
        RegisteredStudent studentA = createStudent("metaA");
        createFinishedStudy(studentA.userId(), contentId, today(), 90);
        createActiveSession(studentA.userId(), contentId, FIXED_NOW.minusSeconds(40 * 60L));

        RegisteredStudent studentB = createStudent("metaB");
        createFinishedStudy(studentB.userId(), contentId, today(), 120);
        createFinishedStudy(studentB.userId(), contentId, today(), 30);

        RegisteredStudent studentC = createStudent("metaC");
        createFinishedStudy(studentC.userId(), contentId, today(), 119);

        JsonNode goalTable = dashboard(masterToken()).get("cuiudosMetaHoje");
        assertThat(goalTable.size()).isEqualTo(2);
        assertThat(goalTable.get(0).get("usuarioId").asLong()).isEqualTo(studentB.userId());
        assertThat(goalTable.get(0).get("minutosEstudadosHoje").asInt()).isEqualTo(150);
        assertThat(goalTable.get(0).get("estudandoAgora").asBoolean()).isFalse();

        int studentAIndex = indexOfUser(goalTable, studentA.userId());
        assertThat(studentAIndex).isGreaterThanOrEqualTo(0);
        assertThat(goalTable.get(studentAIndex).get("minutosEstudadosHoje").asInt()).isEqualTo(130);
        assertThat(goalTable.get(studentAIndex).get("tempoFormatado").asText()).isEqualTo("2h 10min");
        assertThat(goalTable.get(studentAIndex).get("estudandoAgora").asBoolean()).isTrue();
        assertThat(indexOfUser(goalTable, studentC.userId())).isEqualTo(-1);
    }

    @Test
    void activeSessionCrossingMidnightAddsOnlyTheSliceForToday() throws Exception {
        long contentId = contentId("ALC");
        RegisteredStudent reachesGoal = createStudent("viradagoal");
        createFinishedStudy(reachesGoal.userId(), contentId, today(), 80);
        Instant yesterdayAt2330 = LocalDateTime.of(today().minusDays(1),
                java.time.LocalTime.of(23, 30)).atZone(SAO_PAULO).toInstant();
        createActiveSession(reachesGoal.userId(), contentId, yesterdayAt2330);

        RegisteredStudent belowGoal = createStudent("viradabelow");
        createFinishedStudy(belowGoal.userId(), contentId, today(), 60);
        createActiveSession(belowGoal.userId(), contentId, yesterdayAt2330);

        JsonNode goalTable = dashboard(masterToken()).get("cuiudosMetaHoje");
        int reachesGoalIndex = indexOfUser(goalTable, reachesGoal.userId());
        assertThat(reachesGoalIndex).isGreaterThanOrEqualTo(0);
        assertThat(goalTable.get(reachesGoalIndex).get("minutosEstudadosHoje").asInt()).isEqualTo(125);
        assertThat(goalTable.get(reachesGoalIndex).get("tempoFormatado").asText()).isEqualTo("2h 05min");
        assertThat(indexOfUser(goalTable, belowGoal.userId())).isEqualTo(-1);
    }

    @Test
    void hourBankRankingIncludesOnlyActiveStudentsInBalanceAndBlocksOrder() throws Exception {
        RegisteredStudent first = createStudent("ranking1");
        setBalanceAndBlocks(first.userId(), 300, 1);
        RegisteredStudent second = createStudent("ranking2");
        setBalanceAndBlocks(second.userId(), 120, 3);
        RegisteredStudent third = createStudent("ranking3");
        setBalanceAndBlocks(third.userId(), 0, 2);

        RegisteredStudent eliminated = createStudent("rankingeliminated");
        markEliminated(eliminated.userId(), today(), -120);
        RegisteredStudent removed = createStudent("rankingremoved");
        jdbcTemplate.update("UPDATE users SET status = 'REMOVIDO', deleted_at = ? WHERE id = ?",
                FIXED_NOW.toString(), removed.userId());

        JsonNode ranking = dashboard(masterToken()).get("rankingBancoHoras");
        assertThat(ranking.size()).isEqualTo(3);
        assertRankingEntry(ranking.get(0), 1, first.userId(), 300, 1);
        assertRankingEntry(ranking.get(1), 2, second.userId(), 120, 3);
        assertRankingEntry(ranking.get(2), 3, third.userId(), 0, 2);
        assertThat(indexOfUser(ranking, eliminated.userId())).isEqualTo(-1);
        assertThat(indexOfUser(ranking, removed.userId())).isEqualTo(-1);
    }

    @Test
    void eliminatedStudentLeavesWeakListAndReturnsToHourBankAfterReactivation() throws Exception {
        RegisteredStudent student = createStudent("reativacao");
        markEliminated(student.userId(), today(), -120);

        JsonNode before = dashboard(masterToken());
        int eliminatedIndex = indexOfUser(before.get("cuiudosFracotes"), student.userId());
        assertThat(eliminatedIndex).isGreaterThanOrEqualTo(0);
        assertThat(before.get("cuiudosFracotes").get(eliminatedIndex).get("dataEliminacao").asText())
                .isEqualTo(today().toString());
        assertThat(before.get("cuiudosFracotes").get(eliminatedIndex).get("saldoFormatado").asText())
                .isEqualTo("-2h 00min");
        assertThat(indexOfUser(before.get("rankingBancoHoras"), student.userId())).isEqualTo(-1);

        mockMvc.perform(post("/api/v1/admin/users/{userId}/reactivate", student.userId())
                        .header("Authorization", "Bearer " + masterToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bloqueiosExtras\":0,\"motivo\":\"Validação da reativação\"}"))
                .andExpect(status().isOk());

        JsonNode after = dashboard(masterToken());
        assertThat(indexOfUser(after.get("cuiudosFracotes"), student.userId())).isEqualTo(-1);
        int rankingIndex = indexOfUser(after.get("rankingBancoHoras"), student.userId());
        assertThat(rankingIndex).isGreaterThanOrEqualTo(0);
        assertThat(after.get("rankingBancoHoras").get(rankingIndex).get("saldoMinutos").asInt()).isZero();
        assertThat(after.get("rankingBancoHoras").get(rankingIndex).get("saldoFormatado").asText())
                .isEqualTo("0h 00min");
    }

    @Test
    void eliminatedStudentCanReadAllThreeTablesAndIsHighlightedInOwnWeakRow() throws Exception {
        RegisteredStudent active = createStudent("visivelativo");
        createFinishedStudy(active.userId(), contentId("AOC"), today(), 120);
        setBalanceAndBlocks(active.userId(), 90, 1);

        RegisteredStudent eliminated = createStudent("visiveleliminado");
        markEliminated(eliminated.userId(), today(), -120);

        JsonNode dashboard = dashboard(eliminated.token());
        assertThat(dashboard.get("cuiudosMetaHoje").size()).isEqualTo(1);
        assertThat(dashboard.get("rankingBancoHoras").size()).isEqualTo(1);
        assertThat(dashboard.get("cuiudosFracotes").size()).isEqualTo(1);
        int ownIndex = indexOfUser(dashboard.get("cuiudosFracotes"), eliminated.userId());
        assertThat(ownIndex).isGreaterThanOrEqualTo(0);
        assertThat(dashboard.get("cuiudosFracotes").get(ownIndex).get("nomeExibicao").asText())
                .isEqualTo(eliminated.displayName());
    }

    @Test
    void administrativeHourRemovalImmediatelyRemovesStudentFromDailyGoalTable() throws Exception {
        RegisteredStudent student = createStudent("remocaoMeta");
        long contentId = contentId("AOC");
        long removableSessionId = createFinishedStudy(student.userId(), contentId, today(), 120);
        createFinishedStudy(student.userId(), contentId, today(), 10);
        setBalanceAndBlocks(student.userId(), 130, 1);

        JsonNode before = dashboard(masterToken());
        int beforeIndex = indexOfUser(before.get("cuiudosMetaHoje"), student.userId());
        assertThat(beforeIndex).isGreaterThanOrEqualTo(0);
        assertThat(before.get("cuiudosMetaHoje").get(beforeIndex).get("minutosEstudadosHoje").asInt())
                .isEqualTo(130);

        mockMvc.perform(post("/api/v1/admin/sessions/{sessionId}/remove-hours", removableSessionId)
                        .header("Authorization", "Bearer " + masterToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"minutosRemover\":20,\"motivo\":\"Ajuste da meta diária\"}"))
                .andExpect(status().isOk());

        JsonNode after = dashboard(masterToken());
        assertThat(indexOfUser(after.get("cuiudosMetaHoje"), student.userId())).isEqualTo(-1);
        assertThat(scalarInt("SELECT balance_minutes FROM users WHERE id = ?", student.userId())).isEqualTo(110);
        assertThat(scalarInt("SELECT SUM(credited_minutes - removed_minutes) "
                + "FROM study_session_daily_slices WHERE user_id = ? AND reference_date = ?",
                student.userId(), today().toString())).isEqualTo(110);
    }

    private void assertRankingEntry(JsonNode row, int position, long userId, int balanceMinutes, int blocks) {
        assertThat(row.get("posicao").asInt()).isEqualTo(position);
        assertThat(row.get("usuarioId").asLong()).isEqualTo(userId);
        assertThat(row.get("saldoMinutos").asInt()).isEqualTo(balanceMinutes);
        assertThat(row.get("bloqueios").asInt()).isEqualTo(blocks);
    }

    private JsonNode dashboard(String token) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/dashboard")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private String masterToken() throws Exception {
        return login("admin", "admin-test-pass");
    }

    private RegisteredStudent createStudent(String prefix) throws Exception {
        String username = "s95" + prefix + USER_SEQUENCE.incrementAndGet();
        String displayName = "Aluno " + prefix + " " + USER_SEQUENCE.get();
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"nomeExibicao\":\""
                                + displayName + "\",\"password\":\"senha123\"}"))
                .andExpect(status().isCreated());
        long userId = scalarLong("SELECT id FROM users WHERE username = ? COLLATE NOCASE", username);
        return new RegisteredStudent(userId, username, displayName, login(username, "senha123"));
    }

    private String login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private long contentId(String contentName) {
        return scalarLong("SELECT id FROM contents WHERE name = ? COLLATE NOCASE AND is_active = 1", contentName);
    }

    private long createFinishedStudy(long userId, long contentId, LocalDate referenceDate, int minutes) {
        Instant endedAt = FIXED_NOW.minusSeconds(30);
        Instant startedAt = endedAt.minusSeconds(minutes * 60L);
        long sessionId = insertSession(userId, contentId, startedAt, endedAt,
                "FINALIZADA_MANUAL", minutes, 0);
        insertSlice(sessionId, userId, contentId, referenceDate, minutes, 0);
        return sessionId;
    }

    private long createActiveSession(long userId, long contentId, Instant startedAt) {
        return insertSession(userId, contentId, startedAt, null, "EM_ANDAMENTO", 0, 0);
    }

    private long insertSession(long userId, long contentId, Instant startedAt, Instant endedAt,
            String status, int creditedMinutes, int removedMinutes) {
        String started = startedAt.toString();
        String ended = endedAt == null ? null : endedAt.toString();
        return jdbcTemplate.queryForObject("""
                INSERT INTO study_sessions (
                    user_id, content_id, started_at, last_checkpoint_at, ended_at, status,
                    total_credited_minutes, removed_minutes, timeout_notified, created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 0, ?, ?)
                RETURNING id
                """, Long.class, userId, contentId, started, ended == null ? started : ended,
                ended, status, creditedMinutes, removedMinutes, started, ended == null ? started : ended);
    }

    private void insertSlice(long sessionId, long userId, long contentId,
            LocalDate referenceDate, int creditedMinutes, int removedMinutes) {
        String now = FIXED_NOW.toString();
        jdbcTemplate.update("""
                INSERT INTO study_session_daily_slices (
                    session_id, user_id, content_id, reference_date,
                    credited_minutes, removed_minutes, created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, sessionId, userId, contentId, referenceDate.toString(), creditedMinutes,
                removedMinutes, now, now);
    }

    private void markEliminated(long userId, LocalDate eliminatedAt, int balanceMinutes) {
        jdbcTemplate.update("""
                UPDATE users
                   SET status = 'ELIMINADO', eliminated_at = ?, balance_minutes = ?, block_cards = 0
                 WHERE id = ?
                """, eliminatedAt.toString(), balanceMinutes, userId);
    }

    private void setBalanceAndBlocks(long userId, int balanceMinutes, int blocks) {
        jdbcTemplate.update("UPDATE users SET balance_minutes = ?, block_cards = ? WHERE id = ?",
                balanceMinutes, blocks, userId);
    }

    private LocalDate today() {
        return FIXED_NOW.atZone(SAO_PAULO).toLocalDate();
    }

    private int indexOfUser(JsonNode rows, long userId) {
        for (int index = 0; index < rows.size(); index++) {
            if (rows.get(index).get("usuarioId").asLong() == userId) {
                return index;
            }
        }
        return -1;
    }

    private long scalarLong(String sql, Object... arguments) {
        Long value = jdbcTemplate.queryForObject(sql, Long.class, arguments);
        return value == null ? 0L : value;
    }

    private int scalarInt(String sql, Object... arguments) {
        Integer value = jdbcTemplate.queryForObject(sql, Integer.class, arguments);
        return value == null ? 0 : value;
    }

    private static Path createTemporaryDatabasePath() {
        try {
            Path database = Files.createTempFile("cuiudo-home-community-test-", ".db");
            Files.deleteIfExists(database);
            database.toFile().deleteOnExit();
            return database;
        } catch (IOException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    private record RegisteredStudent(long userId, String username, String displayName, String token) {
    }

    @TestConfiguration
    static class FixedClockConfiguration {
        @Bean
        @Primary
        Clock fixedApplicationClock() {
            return Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
        }
    }
}
