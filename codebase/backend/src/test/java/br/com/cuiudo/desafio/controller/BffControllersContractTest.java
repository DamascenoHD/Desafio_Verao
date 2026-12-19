package br.com.cuiudo.desafio.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import br.com.cuiudo.desafio.security.InternalJobTokenFilter;
import br.com.cuiudo.desafio.security.JwtAuthenticationFilter;
import br.com.cuiudo.desafio.service.AdminAuditService;
import br.com.cuiudo.desafio.service.AdminContentService;
import br.com.cuiudo.desafio.service.AdminSessionService;
import br.com.cuiudo.desafio.service.AdminUserService;
import br.com.cuiudo.desafio.security.AuthCookieManager;
import br.com.cuiudo.desafio.security.CsrfHeaderAndOriginFilter;
import br.com.cuiudo.desafio.service.AuthService;
import br.com.cuiudo.desafio.service.DashboardService;
import br.com.cuiudo.desafio.service.StudyService;

/**
 * Testes de contrato MVC para validações de entrada.
 *
 * A autenticação/autorização e os fluxos reais dos serviços são cobertos pelos
 * testes de integração. Aqui os filtros são desabilitados para que cada teste
 * alcance a validação do controller sem depender de tokens ou banco de dados.
 */
@WebMvcTest(controllers = {
        AuthController.class,
        DashboardController.class,
        StudyController.class,
        AdminController.class
})
@AutoConfigureMockMvc(addFilters = false)
class BffControllersContractTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AuthService authService;

    @MockBean
    private AuthCookieManager authCookieManager;

    @MockBean
    private CsrfHeaderAndOriginFilter csrfHeaderAndOriginFilter;

    @MockBean
    private DashboardService dashboardService;

    @MockBean
    private StudyService studyService;

    @MockBean
    private AdminUserService adminUserService;

    @MockBean
    private AdminContentService adminContentService;

    @MockBean
    private AdminSessionService adminSessionService;

    @MockBean
    private AdminAuditService adminAuditService;

    // Os filtros são mockados para evitar carregar repositórios/segredos na fatia MVC.
    @MockBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @MockBean
    private InternalJobTokenFilter internalJobTokenFilter;

    @Test
    void shouldReturnStandardPortugueseErrorForInvalidRegistration() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"ab\",\"nomeExibicao\":\"Aluno de Teste\",\"password\":\"senha123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.erro").value("ERRO_VALIDACAO"))
                .andExpect(jsonPath("$.mensagem").value("Um ou mais campos possuem valores inválidos."))
                .andExpect(jsonPath("$.caminho").value("/api/v1/auth/register"))
                .andExpect(jsonPath("$.correlationId").exists())
                .andExpect(jsonPath("$.detalhes.length()").value(org.hamcrest.Matchers.greaterThan(0)))
                .andExpect(jsonPath("$.detalhes[0].mensagem")
                        .value("O nome de usuário deve possuir entre 3 e 40 caracteres."));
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
