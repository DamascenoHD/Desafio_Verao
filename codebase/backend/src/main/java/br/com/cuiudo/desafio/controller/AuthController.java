package br.com.cuiudo.desafio.controller;

import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Autenticação", description = "Endpoints mockados de autenticação e cadastro.")
public class AuthController {

    private static final Logger LOGGER = LoggerFactory.getLogger(AuthController.class);

    @PostMapping("/login")
    @Operation(summary = "Realizar login", description = "Retorna usuário e token fictício. Não valida credenciais nesta sprint.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Login demonstrativo realizado."),
            @ApiResponse(responseCode = "400", description = "Corpo da requisição inválido."),
            @ApiResponse(responseCode = "401", description = "Credenciais inválidas no contrato futuro.") })
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        LOGGER.info("Requisição mockada de login recebida para username={}", request.username());
        boolean master = "admin".equals(request.username());
        UserSummaryResponse user = master ? masterUser() : studentUser(2L, request.username(), "Guilherme Ottz");
        return ResponseEntity.ok(new LoginResponse(master ? "mock-jwt-token-admin" : "mock-jwt-token-student", user));
    }

    @PostMapping("/register")
    @Operation(summary = "Cadastrar estudante", description = "Simula o cadastro de um estudante ativo com um bloqueio inicial.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Cadastro demonstrativo realizado."),
            @ApiResponse(responseCode = "400", description = "Falha de validação dos campos."),
            @ApiResponse(responseCode = "409", description = "Nome de usuário já utilizado no contrato futuro.") })
    public ResponseEntity<RegisterResponse> register(@Valid @RequestBody RegisterRequest request) {
        LOGGER.info("Requisição mockada de cadastro recebida para username={}", request.username());
        return ResponseEntity.status(HttpStatus.CREATED).body(new RegisterResponse(
                12L, request.username(), request.nomeExibicao(), "Cadastro realizado com sucesso."));
    }

    @PostMapping("/logout")
    @Operation(summary = "Encerrar sessão", description = "Retorna a confirmação mockada de logout; não invalida token nesta sprint.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Sessão demonstrativa encerrada."),
            @ApiResponse(responseCode = "401", description = "Usuário não autenticado no contrato futuro.") })
    public ResponseEntity<MessageResponse> logout() {
        LOGGER.info("Requisição mockada de logout recebida.");
        return ResponseEntity.ok(new MessageResponse("Sessão encerrada com sucesso."));
    }

    @GetMapping("/me")
    @Operation(summary = "Consultar usuário atual", description = "Retorna um estudante fictício como usuário atual.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Usuário atual demonstrativo retornado."),
            @ApiResponse(responseCode = "401", description = "Usuário não autenticado no contrato futuro.") })
    public ResponseEntity<UserSummaryResponse> me() {
        LOGGER.info("Requisição mockada de usuário atual recebida.");
        return ResponseEntity.ok(studentUser(2L, "guilherme", "Guilherme Ottz"));
    }

    private UserSummaryResponse masterUser() {
        return new UserSummaryResponse(1L, "admin", "Administrador", "MASTER", "ATIVO",
                true, 0, "0h 00min", 0, null);
    }

    private UserSummaryResponse studentUser(Long id, String username, String name) {
        return new UserSummaryResponse(id, username, name, "STUDENT", "ATIVO",
                false, 240, "4h 00min", 2, null);
    }
}
