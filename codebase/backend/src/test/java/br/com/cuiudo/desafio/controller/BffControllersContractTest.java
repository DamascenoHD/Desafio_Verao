package br.com.cuiudo.desafio.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.containsInAnyOrder;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;


@WebMvcTest(controllers = {
        AuthController.class,
        DashboardController.class,
        ContentController.class,
        StudyController.class,
        AdminController.class,
        InternalJobController.class,
        HealthController.class
})
class BffControllersContractTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        when(jdbcTemplate.queryForObject("SELECT 1", Integer.class)).thenReturn(1);
    }

    @Test
    void shouldReturnSuccessForEveryMockedEndpoint() throws Exception {
        // Autenticação — 4 endpoints.
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario.perfil").value("MASTER"));

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"novo.aluno\",\"nomeExibicao\":\"Novo Aluno\",\"password\":\"senha123\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.mensagem").value("Cadastro realizado com sucesso."));

        mockMvc.perform(post("/api/v1/auth/logout"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensagem").value("Sessão encerrada com sucesso."));

        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nomeExibicao").value("Guilherme Ottz"));

        // Dashboard e conteúdos — 2 endpoints.
        mockMvc.perform(get("/api/v1/dashboard").param("ano", "2026").param("mes", "12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario.saldoMinutos").value(240))
                .andExpect(jsonPath("$.topConteudos.length()").value(3))
                .andExpect(jsonPath("$.alunosOnline.length()").value(2))
                .andExpect(jsonPath("$.alunosOnline[0].minutosDecorridos").value(118))
                .andExpect(jsonPath("$.alunosOnline[1].minutosDecorridos").value(42));

        mockMvc.perform(get("/api/v1/contents"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[4].nome").value("Engenharia de Software"));

        // Sessões de estudo — 3 endpoints.
        mockMvc.perform(post("/api/v1/studies/start")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contentId\":1}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.conteudoNome").value("AOC"));

        mockMvc.perform(post("/api/v1/studies/stop"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FINALIZADA_MANUAL"));

        mockMvc.perform(post("/api/v1/studies/46/ack-timeout"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensagem").value("Notificação confirmada."));

        // Administração — 12 endpoints.
        mockMvc.perform(get("/api/v1/admin/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4));

        mockMvc.perform(post("/api/v1/admin/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"novo.aluno\",\"nomeExibicao\":\"Novo Aluno\",\"password\":\"senha123\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.perfil").value("STUDENT"));

        mockMvc.perform(delete("/api/v1/admin/users/2"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/admin/users/4/reactivate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bloqueiosExtras\":0,\"motivo\":\"Revisao administrativa\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario.status").value("ATIVO"));

        mockMvc.perform(post("/api/v1/admin/users/2/blocks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantidade\":1,\"motivo\":\"Reconhecimento\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bloqueiosAtuais").value(3));

        mockMvc.perform(get("/api/v1/admin/contents"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[5].ativo").value(false));

        mockMvc.perform(post("/api/v1/admin/contents")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Banco de Dados II\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nome").value("Banco de Dados II"));

        mockMvc.perform(delete("/api/v1/admin/contents/6"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/admin/sessions").param("page", "0").param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].status").value("EM_ANDAMENTO"));

        mockMvc.perform(post("/api/v1/admin/sessions/45/force-stop")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"minutosMantidos\":30,\"motivo\":\"Esqueceu sessao aberta\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/admin/sessions/44/remove-hours")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"minutosRemover\":60,\"motivo\":\"Esqueceu de finalizar\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldoAtualUsuarioMinutos").value(120));

        mockMvc.perform(get("/api/v1/admin/audit-logs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        // Saúde e jobs internos — 3 endpoints.
        mockMvc.perform(get("/api/v1/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bancoDados").value("OK"));

        mockMvc.perform(post("/api/v1/internal/jobs/daily-closing"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensagem").value("Fechamento concluído."));

        mockMvc.perform(post("/api/v1/internal/jobs/vault-snapshot"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.integridade").value("OK"));
    }

    @Test
    void shouldReturnStandardPortugueseErrorForInvalidRegistration() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"ab\",\"nomeExibicao\":\"\",\"password\":\"123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.erro").value("ERRO_VALIDACAO"))
                .andExpect(jsonPath("$.mensagem").value("Um ou mais campos possuem valores inválidos."))
                .andExpect(jsonPath("$.caminho").value("/api/v1/auth/register"))
                .andExpect(jsonPath("$.correlationId").exists())
                .andExpect(jsonPath("$.detalhes.length()").value(org.hamcrest.Matchers.greaterThan(0)))
                .andExpect(jsonPath("$.detalhes[*].mensagem",
                        org.hamcrest.Matchers.hasItem("O nome de usuário deve possuir entre 3 e 40 caracteres.")))    
                .andExpect(jsonPath("$.detalhes[*].campo",
                        org.hamcrest.Matchers.hasItems(
                                "username", "nomeExibicao", "password")));
        }

    @Test
    void shouldRejectDashboardMonthOutsideAllowedRange() throws Exception {
        mockMvc.perform(get("/api/v1/dashboard").param("mes", "13"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.caminho").value("/api/v1/dashboard"));
    }

    @Test
    void shouldRejectStudyStartWithoutContentId() throws Exception {
        mockMvc.perform(post("/api/v1/studies/start")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erro").value("ERRO_VALIDACAO"))
                .andExpect(jsonPath("$.detalhes[0].campo").value("contentId"));
    }

    @Test
    void shouldRejectZeroGrantedBlocks() throws Exception {
        mockMvc.perform(post("/api/v1/admin/users/2/blocks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantidade\":0,\"motivo\":\"Teste de validacao\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erro").value("ERRO_VALIDACAO"))
                .andExpect(jsonPath("$.detalhes[0].campo").value("quantidade"));
    }
}
