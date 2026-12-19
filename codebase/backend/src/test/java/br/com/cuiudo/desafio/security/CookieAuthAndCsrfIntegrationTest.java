package br.com.cuiudo.desafio.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class CookieAuthAndCsrfIntegrationTest {

    private static final String JWT_SECRET = "c3ByaW50NC1sb2NhbC1kZXZlbG9wbWVudC1zZWNyZXQtMzItYnl0ZXM=";
    private static final Path TEST_DIRECTORY = createTemporaryDirectory();
    private static final Path TEST_DATABASE = TEST_DIRECTORY.resolve("cookie-auth-test.db");
    private static final Path APP_TEMP_DIRECTORY = TEST_DIRECTORY.resolve("app-tmp");

    @Autowired
    private MockMvc mockMvc;

    @DynamicPropertySource
    static void configureTestProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> "jdbc:sqlite:" + TEST_DATABASE);
        registry.add("ADMIN_DEFAULT_USERNAME", () -> "admin");
        registry.add("ADMIN_DEFAULT_PASSWORD", () -> "admin-test-pass");
        registry.add("JWT_SECRET", () -> JWT_SECRET);
        registry.add("JWT_EXPIRATION_MINUTES", () -> "480");
        registry.add("INTERNAL_SCHEDULER_TOKEN", () -> "internal-job-test-token-123456");
        registry.add("CORS_ALLOWED_ORIGINS", () -> "http://localhost:3000");
        registry.add("app.auth.transport-mode", () -> "COOKIE_HTTPONLY");
        registry.add("app.auth.cookie-name", () -> "cuiudo_access_token");
        registry.add("app.auth.cookie-secure", () -> "false");
        registry.add("app.auth.cookie-same-site", () -> "Lax");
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
    void loginEmitsHttpOnlyCookieAndDoesNotExposeTokenInJson() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .header("X-Requested-With", "CuiudoWeb")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"admin-test-pass\"}"))
                .andExpect(status().isOk())
                .andExpect(header().string("Set-Cookie",
                        org.hamcrest.Matchers.allOf(
                                org.hamcrest.Matchers.containsString("cuiudo_access_token="),
                                org.hamcrest.Matchers.containsString("HttpOnly"),
                                org.hamcrest.Matchers.containsString("SameSite=Lax"))))
                .andExpect(jsonPath("$.token").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.usuario.username").value("admin"));
    }

    @Test
    void authMeAcceptsOnlyTheHttpOnlyCookieWithoutAuthorizationHeader() throws Exception {
        Cookie cookie = loginAndGetCookie();

        mockMvc.perform(get("/api/v1/auth/me").cookie(cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("admin"));
    }

    @Test
    void mutatingRequestWithoutRequestedWithHeaderIsBlockedAsCsrf() throws Exception {
        Cookie cookie = loginAndGetCookie();

        mockMvc.perform(post("/api/v1/studies/start")
                        .cookie(cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.erro").value("CSRF_BLOQUEADO"))
                .andExpect(jsonPath("$.mensagem")
                        .value("Requisição bloqueada pela proteção de segurança (CSRF)."));
    }

    @Test
    void mutatingRequestFromUntrustedOriginIsBlocked() throws Exception {
        Cookie cookie = loginAndGetCookie();

        mockMvc.perform(post("/api/v1/studies/start")
                        .cookie(cookie)
                        .header("X-Requested-With", "CuiudoWeb")
                        .header("Origin", "https://site-malicioso.com")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void logoutExpiresTheAuthenticationCookie() throws Exception {
        Cookie cookie = loginAndGetCookie();

        mockMvc.perform(post("/api/v1/auth/logout")
                        .cookie(cookie)
                        .header("X-Requested-With", "CuiudoWeb"))
                .andExpect(status().isOk())
                .andExpect(header().string("Set-Cookie",
                        org.hamcrest.Matchers.allOf(
                                org.hamcrest.Matchers.containsString("cuiudo_access_token="),
                                org.hamcrest.Matchers.containsString("Max-Age=0"),
                                org.hamcrest.Matchers.containsString("HttpOnly"))));
    }

    private Cookie loginAndGetCookie() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .header("X-Requested-With", "CuiudoWeb")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"admin-test-pass\"}"))
                .andExpect(status().isOk())
                .andReturn();
        Cookie cookie = result.getResponse().getCookie("cuiudo_access_token");
        assertThat(cookie).isNotNull();
        assertThat(cookie.isHttpOnly()).isTrue();
        assertThat(cookie.getValue()).isNotBlank();
        return cookie;
    }

    private static Path createTemporaryDirectory() {
        try {
            return Files.createTempDirectory("cuiudo-cookie-csrf-test-");
        } catch (Exception exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }
}
