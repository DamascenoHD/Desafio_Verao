package br.com.cuiudo.desafio.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
class AdminContentIntegrationTest {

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
        registry.add("INTERNAL_SCHEDULER_TOKEN", () -> "internal-job-test-token-sprint6");
        registry.add("CORS_ALLOWED_ORIGINS", () -> "http://localhost:3000");
    }

    @Test
    void studentReceivesForbiddenForAllAdministrativeContentEndpoints() throws Exception {
        RegisteredUser student = createStudent("bloqueio");
        long existingContentId = activeContentId("AOC");

        mockMvc.perform(get("/api/v1/admin/contents")
                        .header("Authorization", "Bearer " + student.token()))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/admin/contents")
                        .header("Authorization", "Bearer " + student.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Conteúdo indevido\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/v1/admin/contents/{contentId}", existingContentId)
                        .header("Authorization", "Bearer " + student.token()))
                .andExpect(status().isForbidden());
    }

    @Test
    void masterCreatesContentAndPersistsCreateAudit() throws Exception {
        String masterToken = masterToken();
        long adminId = masterUserId();

        MvcResult createdResult = mockMvc.perform(post("/api/v1/admin/contents")
                        .header("Authorization", "Bearer " + masterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Estruturas de Dados\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nome").value("Estruturas de Dados"))
                .andExpect(jsonPath("$.ativo").value(true))
                .andExpect(jsonPath("$.criadoEm").isNotEmpty())
                .andReturn();
        long contentId = objectMapper.readTree(createdResult.getResponse().getContentAsString())
                .get("id").asLong();

        mockMvc.perform(get("/api/v1/admin/contents")
                        .header("Authorization", "Bearer " + masterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.nome == 'Estruturas de Dados' && @.ativo == true)]").isNotEmpty());

        mockMvc.perform(get("/api/v1/contents")
                        .header("Authorization", "Bearer " + masterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.nome == 'Estruturas de Dados')]").isNotEmpty());

        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM admin_adjustments WHERE admin_user_id = ? AND target_user_id = ? "
                        + "AND action_type = 'CREATE_CONTENT' AND content_id = ?",
                Integer.class, adminId, adminId, contentId)).isEqualTo(1);
    }

    @Test
    void activeContentNameIsUniqueIgnoringCaseAndOuterWhitespace() throws Exception {
        String masterToken = masterToken();
        mockMvc.perform(post("/api/v1/admin/contents")
                        .header("Authorization", "Bearer " + masterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Banco de Dados II\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/admin/contents")
                        .header("Authorization", "Bearer " + masterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"  banco de dados ii  \"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem").value("Já existe um conteúdo ativo com este nome."));
    }

    @Test
    void deletingContentIsSoftDeleteAuditedAndNotRepeatable() throws Exception {
        String masterToken = masterToken();
        long adminId = masterUserId();
        long contentId = createContent(masterToken, "Sistemas Operacionais");

        mockMvc.perform(delete("/api/v1/admin/contents/{contentId}", contentId)
                        .header("Authorization", "Bearer " + masterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensagem").value(
                        "Conteúdo removido com sucesso. O histórico de horas já estudadas foi preservado."));

        mockMvc.perform(get("/api/v1/contents")
                        .header("Authorization", "Bearer " + masterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.nome == 'Sistemas Operacionais')]").isEmpty());

        mockMvc.perform(get("/api/v1/admin/contents")
                        .header("Authorization", "Bearer " + masterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.nome == 'Sistemas Operacionais' && @.ativo == false)]").isNotEmpty());

        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM admin_adjustments WHERE admin_user_id = ? AND target_user_id = ? "
                        + "AND action_type = 'DELETE_CONTENT' AND content_id = ?",
                Integer.class, adminId, adminId, contentId)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT deleted_at FROM contents WHERE id = ? AND is_active = 0", String.class, contentId))
                .isNotBlank();

        mockMvc.perform(delete("/api/v1/admin/contents/{contentId}", contentId)
                        .header("Authorization", "Bearer " + masterToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensagem").value("Conteúdo não encontrado ou já removido."));
    }

    @Test
    void removedContentNameCanBeCreatedAgain() throws Exception {
        String masterToken = masterToken();
        long firstId = createContent(masterToken, "Compiladores II");
        mockMvc.perform(delete("/api/v1/admin/contents/{contentId}", firstId)
                        .header("Authorization", "Bearer " + masterToken))
                .andExpect(status().isOk());

        MvcResult recreatedResult = mockMvc.perform(post("/api/v1/admin/contents")
                        .header("Authorization", "Bearer " + masterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Compiladores II\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nome").value("Compiladores II"))
                .andExpect(jsonPath("$.ativo").value(true))
                .andReturn();
        long secondId = objectMapper.readTree(recreatedResult.getResponse().getContentAsString())
                .get("id").asLong();

        assertThat(secondId).isNotEqualTo(firstId);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM contents WHERE name = ? COLLATE NOCASE AND is_active = 1",
                Integer.class, "Compiladores II")).isEqualTo(1);
    }

    @Test
    void studentCannotStartStudyWithRemovedContent() throws Exception {
        String masterToken = masterToken();
        long contentId = createContent(masterToken, "Arquitetura de Computadores II");
        mockMvc.perform(delete("/api/v1/admin/contents/{contentId}", contentId)
                        .header("Authorization", "Bearer " + masterToken))
                .andExpect(status().isOk());

        RegisteredUser student = createStudent("conteudoinativo");
        mockMvc.perform(post("/api/v1/studies/start")
                        .header("Authorization", "Bearer " + student.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contentId\":" + contentId + "}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensagem").value("Conteúdo não encontrado ou inativo."));
    }

    @Test
    void runningSessionCanFinishAfterContentRemovalAndHistoricalRankingRemains() throws Exception {
        String masterToken = masterToken();
        long contentId = createContent(masterToken, "Banco de Dados Avançado");
        RegisteredUser student = createStudent("historico");
        long sessionId = startStudy(student.token(), contentId);

        Instant retroactiveStart = Instant.now().truncatedTo(ChronoUnit.SECONDS).minusSeconds(65 * 60L + 10);
        jdbcTemplate.update(
                "UPDATE study_sessions SET started_at = ?, last_checkpoint_at = ? WHERE id = ?",
                retroactiveStart.toString(), retroactiveStart.toString(), sessionId);

        mockMvc.perform(get("/api/v1/dashboard")
                        .header("Authorization", "Bearer " + student.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alunosOnline[?(@.usuarioId == " + student.userId()
                        + ")].conteudoNome").value(org.hamcrest.Matchers.hasItem("Banco de Dados Avançado")));

        mockMvc.perform(delete("/api/v1/admin/contents/{contentId}", contentId)
                        .header("Authorization", "Bearer " + masterToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/dashboard")
                        .header("Authorization", "Bearer " + student.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alunosOnline[?(@.usuarioId == " + student.userId()
                        + ")].conteudoNome").value(org.hamcrest.Matchers.hasItem("Banco de Dados Avançado")));

        mockMvc.perform(post("/api/v1/studies/stop")
                        .header("Authorization", "Bearer " + student.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sessaoId").value(sessionId))
                .andExpect(jsonPath("$.minutosCreditados").value(65))
                .andExpect(jsonPath("$.saldoAtualMinutos").value(65));

        assertThat(jdbcTemplate.queryForObject(
                "SELECT balance_minutes FROM users WHERE id = ?", Integer.class, student.userId()))
                .isEqualTo(65);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM hour_ledger WHERE user_id = ? AND session_id = ? "
                        + "AND entry_type = 'STUDY_CREDIT' AND delta_minutes = 65",
                Integer.class, student.userId(), sessionId)).isEqualTo(1);

        MvcResult dashboardResult = mockMvc.perform(get("/api/v1/dashboard")
                        .header("Authorization", "Bearer " + student.token()))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode topContents = objectMapper.readTree(dashboardResult.getResponse().getContentAsString())
                .get("topConteudos");
        boolean preservedInRanking = false;
        for (JsonNode topContent : topContents) {
            if ("Banco de Dados Avançado".equals(topContent.get("conteudoNome").asText())) {
                assertThat(topContent.get("minutosTotais").asInt()).isEqualTo(65);
                preservedInRanking = true;
            }
        }
        assertThat(preservedInRanking).isTrue();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT is_active FROM contents WHERE id = ?", Integer.class, contentId)).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT status FROM study_sessions WHERE id = ?", String.class, sessionId))
                .isEqualTo("FINALIZADA_MANUAL");
    }

    private String masterToken() throws Exception {
        return login("admin", "admin-test-pass");
    }

    private long masterUserId() {
        return jdbcTemplate.queryForObject(
                "SELECT id FROM users WHERE username = 'admin' COLLATE NOCASE AND deleted_at IS NULL", Long.class);
    }

    private long createContent(String token, String name) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/admin/contents")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(java.util.Map.of("nome", name))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private RegisteredUser createStudent(String prefix) throws Exception {
        String username = "s6" + prefix + USER_SEQUENCE.incrementAndGet();
        String displayName = "Aluno " + username;
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(java.util.Map.of(
                                "username", username,
                                "nomeExibicao", displayName,
                                "password", "senha123"))))
                .andExpect(status().isCreated());
        Long userId = jdbcTemplate.queryForObject(
                "SELECT id FROM users WHERE username = ? COLLATE NOCASE AND deleted_at IS NULL",
                Long.class, username);
        return new RegisteredUser(userId, displayName, login(username, "senha123"));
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

    private long activeContentId(String name) {
        return jdbcTemplate.queryForObject(
                "SELECT id FROM contents WHERE name = ? COLLATE NOCASE AND is_active = 1",
                Long.class, name);
    }

    private String login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(java.util.Map.of(
                                "username", username,
                                "password", password))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private static Path createTemporaryDatabasePath() {
        try {
            Path path = Files.createTempFile("cuiudo-admin-content-integration-", ".db");
            Files.deleteIfExists(path);
            return path;
        } catch (IOException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    private record RegisteredUser(Long userId, String displayName, String token) {
    }
}
