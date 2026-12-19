package br.com.cuiudo.desafio.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.cuiudo.desafio.dto.auth.LoginRequest;
import br.com.cuiudo.desafio.dto.auth.LoginResponse;
import br.com.cuiudo.desafio.dto.auth.RegisterRequest;
import br.com.cuiudo.desafio.dto.auth.RegisterResponse;
import br.com.cuiudo.desafio.dto.auth.UserSummaryResponse;
import br.com.cuiudo.desafio.dto.common.MessageResponse;
import br.com.cuiudo.desafio.security.AuthCookieManager;
import br.com.cuiudo.desafio.security.AuthenticatedUser;
import br.com.cuiudo.desafio.service.AuthService;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Autenticação", description = "Autenticação JWT e cadastro persistido de estudantes.")
public class AuthController {

    private final AuthService authService;
    private final AuthCookieManager authCookieManager;
    private final String transportMode;
    private final long jwtExpirationMinutes;

    public AuthController(
            AuthService authService,
            AuthCookieManager authCookieManager,
            @Value("${app.auth.transport-mode:BEARER}") String transportMode,
            @Value("${JWT_EXPIRATION_MINUTES:480}") long jwtExpirationMinutes) {
        this.authService = authService;
        this.authCookieManager = authCookieManager;
        this.transportMode = transportMode;
        this.jwtExpirationMinutes = jwtExpirationMinutes;
    }

    @PostMapping("/login")
    @Operation(summary = "Realizar login", description = "Valida credenciais BCrypt e emite um JWT Bearer.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Login realizado com sucesso."),
            @ApiResponse(responseCode = "400", description = "Corpo da requisição inválido."),
            @ApiResponse(responseCode = "401", description = "Usuário ou senha inválidos.") })
    public ResponseEntity<LoginResponse> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletResponse servletResponse) {
        LoginResponse loginResponse = authService.login(request);
        if (isCookieTransport()) {
            servletResponse.addHeader(HttpHeaders.SET_COOKIE,
                    authCookieManager.createAuthCookie(loginResponse.token(), jwtExpirationMinutes * 60).toString());
            return ResponseEntity.ok(new LoginResponse(null, loginResponse.usuario()));
        }
        return ResponseEntity.ok(loginResponse);
    }

    @PostMapping("/register")
    @Operation(summary = "Cadastrar estudante", description = "Cria um estudante no SQLite com hash BCrypt e um bloqueio inicial.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Cadastro realizado com sucesso."),
            @ApiResponse(responseCode = "400", description = "Falha de validação dos campos."),
            @ApiResponse(responseCode = "409", description = "Nome de usuário já utilizado.") })
    public ResponseEntity<RegisterResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    @PostMapping("/logout")
    @Operation(summary = "Encerrar sessão", description = "Confirma o logout; o cliente remove o JWT Bearer armazenado localmente.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Sessão encerrada com sucesso."),
            @ApiResponse(responseCode = "401", description = "Usuário não autenticado.") })
    public ResponseEntity<MessageResponse> logout(HttpServletResponse servletResponse) {
        if (isCookieTransport()) {
            servletResponse.addHeader(HttpHeaders.SET_COOKIE, authCookieManager.createLogoutCookie().toString());
        }
        return ResponseEntity.ok(new MessageResponse("Sessão encerrada com sucesso."));
    }

    private boolean isCookieTransport() {
        return "COOKIE_HTTPONLY".equalsIgnoreCase(transportMode);
    }

    @GetMapping("/me")
    @Operation(summary = "Consultar usuário atual", description = "Retorna os dados atuais do usuário autenticado no SQLite.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Usuário atual retornado."),
            @ApiResponse(responseCode = "401", description = "Usuário não autenticado.") })
    public ResponseEntity<UserSummaryResponse> me(@AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.ok(authService.getCurrentUser(user.id()));
    }
}
