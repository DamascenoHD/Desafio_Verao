package br.com.cuiudo.desafio.study;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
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

@SpringBootTest
@AutoConfigureMockMvc
class StudyAndDashboardIntegrationTest {

    private static final String JWT_SECRET = "c3ByaW50NC1sb2NhbC1kZXZlbG9wbWVudC1zZWNyZXQtMzItYnl0ZXM=";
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
        registry.add("INTERNAL_SCHEDULER_TOKEN", () -> "internal-job-test-token-sprint5");
        registry.add("CORS_ALLOWED_ORIGINS", () -> "http://localhost:3000");
    }

    @Test
    void contentsEndpointReturnsFivePersistedSeededContents() throws Exception {
        mockMvc.perform(get("/api/v1/contents").header("Authorization", "Bearer " + masterToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.nome == 'AOC')]").isNotEmpty())
                .andExpect(jsonPath("$[?(@.nome == 'ASDL')]").isNotEmpty())
                .andExpect(jsonPath("$[?(@.nome == 'ALC')]").isNotEmpty())
                .andExpect(jsonPath("$[?(@.nome == 'Cálculo I')]").isNotEmpty())
                .andExpect(jsonPath("$[?(@.nome == 'Engenharia de Software')]").isNotEmpty());
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM contents WHERE is_active = 1", Integer.class)).isEqualTo(5);
    }

    @Test
    void startingStudyCreatesSessionAndDashboardShowsOwnSessionOnline() throws Exception {
        RegisteredUser student = createStudent("inicio");
        long contentId = contentId("AOC");

        MvcResult start = mockMvc.perform(post("/api/v1/studies/start")
                        .header("Authorization", "Bearer " + student.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contentId\":" + contentId + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.conteudoNome").value("AOC"))
                .andReturn();
        long sessionId = objectMapper.readTree(start.getResponse().getContentAsString()).get("sessaoId").asLong();

        MvcResult dashboard = mockMvc.perform(get("/api/v1/dashboard")
                        .header("Authorization", "Bearer " + student.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sessaoAtiva.id").value(sessionId))
                .andReturn();

        JsonNode online = objectMapper.readTree(dashboard.getResponse().getContentAsString()).get("alunosOnline");
        assertThat(online.toString()).contains(student.displayName()).contains("AOC");
    }

    @Test
    void secondActiveStudyForSameUserReturnsConflict() throws Exception {
        RegisteredUser student = createStudent("duplicada");
        long contentId = contentId("AOC");
        startStudy(student.token(), contentId);

        mockMvc.perform(post("/api/v1/studies/start")
                        .header("Authorization", "Bearer " + student.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contentId\":" + contentId + "}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.erro").value("CONFLITO_REGRA_NEGOCIO"))
                .andExpect(jsonPath("$.mensagem").value("Você já possui uma sessão de estudo em andamento."));
    }

    @Test
    void twoDifferentStudentsCanStudyAtTheSameTimeAndAppearInStartOrder() throws Exception {
        RegisteredUser first = createStudent("onlinea");
        RegisteredUser second = createStudent("onlineb");
        long contentId = contentId("ASDL");
        long firstSessionId = startStudy(first.token(), contentId);
        long secondSessionId = startStudy(second.token(), contentId);

        Instant earlier = Instant.now().truncatedTo(ChronoUnit.SECONDS).minusSeconds(90);
        Instant later = earlier.plusSeconds(30);
        jdbcTemplate.update("UPDATE study_sessions SET started_at = ?, last_checkpoint_at = ? WHERE id = ?",
                earlier.toString(), earlier.toString(), firstSessionId);
        jdbcTemplate.update("UPDATE study_sessions SET started_at = ?, last_checkpoint_at = ? WHERE id = ?",
                later.toString(), later.toString(), secondSessionId);

        MvcResult result = mockMvc.perform(get("/api/v1/dashboard")
                        .header("Authorization", "Bearer " + first.token()))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode online = objectMapper.readTree(result.getResponse().getContentAsString()).get("alunosOnline");
        int firstIndex = findOnlineIndex(online, first.userId());
        int secondIndex = findOnlineIndex(online, second.userId());
        assertThat(firstIndex).isGreaterThanOrEqualTo(0);
        assertThat(secondIndex).isGreaterThan(firstIndex);
    }

    @Test
    void stoppingAfterSixtyFiveMinutesCreditsBalanceLedgerSliceAndTopContent() throws Exception {
        RegisteredUser student = createStudent("credito");
        long sessionId = startStudy(student.token(), contentId("AOC"));
        Instant retroactiveStart = Instant.now().truncatedTo(ChronoUnit.SECONDS).minusSeconds(65 * 60L + 10);
        jdbcTemplate.update("UPDATE study_sessions SET started_at = ?, last_checkpoint_at = ? WHERE id = ?",
                retroactiveStart.toString(), retroactiveStart.toString(), sessionId);

        mockMvc.perform(post("/api/v1/studies/stop")
                        .header("Authorization", "Bearer " + student.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sessaoId").value(sessionId))
                .andExpect(jsonPath("$.status").value("FINALIZADA_MANUAL"))
                .andExpect(jsonPath("$.minutosCreditados").value(65))
                .andExpect(jsonPath("$.saldoAtualMinutos").value(65));

        Long userId = student.userId();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT balance_minutes FROM users WHERE id = ?", Integer.class, userId)).isEqualTo(65);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM hour_ledger WHERE user_id = ? AND session_id = ? AND entry_type = 'STUDY_CREDIT' AND delta_minutes = 65",
                Integer.class, userId, sessionId)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM study_session_daily_slices WHERE user_id = ? AND session_id = ? AND credited_minutes = 65",
                Integer.class, userId, sessionId)).isEqualTo(1);

        mockMvc.perform(get("/api/v1/dashboard").header("Authorization", "Bearer " + student.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario.saldoMinutos").value(65))
                .andExpect(jsonPath("$.topConteudos[0].conteudoNome").value("AOC"))
                .andExpect(jsonPath("$.topConteudos[0].tempoFormatado").value("1h 05min"));
    }

    @Test
    void currentCalendarDayTurnsGreenWhenConsolidatedMinutesReachTwoHours() throws Exception {
        RegisteredUser student = createStudent("calendario");
        long sessionId = startStudy(student.token(), contentId("ALC"));
        String now = Instant.now().truncatedTo(ChronoUnit.SECONDS).toString();
        String today = java.time.LocalDate.now(java.time.ZoneId.of("America/Sao_Paulo")).toString();
        jdbcTemplate.update("""
                UPDATE study_sessions
                   SET status = 'FINALIZADA_MANUAL', ended_at = ?, last_checkpoint_at = ?,
                       total_credited_minutes = 120, updated_at = ?
                 WHERE id = ?
                """, now, now, now, sessionId);
        jdbcTemplate.update("""
                INSERT INTO study_session_daily_slices (
                    session_id, user_id, content_id, reference_date,
                    credited_minutes, removed_minutes, created_at, updated_at
                ) VALUES (?, ?, ?, ?, 120, 0, ?, ?)
                """, sessionId, student.userId(), contentId("ALC"), today, now, now);

        mockMvc.perform(get("/api/v1/dashboard")
                        .header("Authorization", "Bearer " + student.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.calendario.dias[?(@.data == '" + today + "')].status")
                        .value(org.hamcrest.Matchers.hasItem("VERDE")));
    }

    @Test
    void eliminatedUserCannotStartStudy() throws Exception {
        RegisteredUser student = createStudent("eliminado");
        jdbcTemplate.update("UPDATE users SET status = 'ELIMINADO', eliminated_at = ? WHERE id = ?",
                java.time.LocalDate.now(java.time.ZoneId.of("America/Sao_Paulo")).toString(), student.userId());

        mockMvc.perform(post("/api/v1/studies/start")
                        .header("Authorization", "Bearer " + student.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contentId\":" + contentId("AOC") + "}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.erro").value("OPERACAO_NAO_PERMITIDA"))
                .andExpect(jsonPath("$.mensagem").value(
                        "Você foi eliminado do desafio e não pode iniciar novas sessões de estudo."));
    }

    private String masterToken() throws Exception {
        return login("admin", "admin-test-pass");
    }

    private RegisteredUser createStudent(String prefix) throws Exception {
        String username = "s5" + prefix + USER_SEQUENCE.incrementAndGet();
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

    private long contentId(String name) {
        return jdbcTemplate.queryForObject(
                "SELECT id FROM contents WHERE name = ? COLLATE NOCASE AND is_active = 1",
                Long.class, name);
    }

    private int findOnlineIndex(JsonNode online, long userId) {
        for (int index = 0; index < online.size(); index++) {
            if (online.get(index).get("usuarioId").asLong() == userId) {
                return index;
            }
        }
        return -1;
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
            Path path = Files.createTempFile("cuiudo-study-integration-", ".db");
            Files.deleteIfExists(path);
            return path;
        } catch (IOException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    private record RegisteredUser(Long userId, String username, String displayName, String token) {
    }
}
