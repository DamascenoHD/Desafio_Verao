package br.com.cuiudo.desafio.controller;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.cuiudo.desafio.dto.admin.AdminCreateUserRequest;
import br.com.cuiudo.desafio.dto.admin.AdminSessionResponse;
import br.com.cuiudo.desafio.dto.admin.AuditLogResponse;
import br.com.cuiudo.desafio.dto.admin.CreateContentRequest;
import br.com.cuiudo.desafio.dto.admin.ForceStopSessionRequest;
import br.com.cuiudo.desafio.dto.admin.GrantBlocksRequest;
import br.com.cuiudo.desafio.dto.admin.GrantBlocksResponse;
import br.com.cuiudo.desafio.dto.admin.ReactivateUserRequest;
import br.com.cuiudo.desafio.dto.admin.ReactivateUserResponse;
import br.com.cuiudo.desafio.dto.admin.RemoveHoursRequest;
import br.com.cuiudo.desafio.dto.admin.RemoveHoursResponse;
import br.com.cuiudo.desafio.dto.auth.UserSummaryResponse;
import br.com.cuiudo.desafio.dto.common.MessageResponse;
import br.com.cuiudo.desafio.dto.content.ContentResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/v1/admin")
@Validated
@Tag(name = "Administração")
@SecurityRequirement(name = "bearerAuth")
public class AdminController {

    private static final Logger LOGGER = LoggerFactory.getLogger(AdminController.class);
    private static final Instant CREATED = Instant.parse("2026-12-01T12:00:00Z");

    @GetMapping("/users")
    @Operation(summary = "Listar usuários", description = "Lista usuários fictícios, com filtros opcionais por status e texto.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Usuários mockados retornados."),
            @ApiResponse(responseCode = "401", description = "Usuário não autenticado no contrato futuro."),
            @ApiResponse(responseCode = "403", description = "Acesso restrito a MASTER no contrato futuro.") })
    public ResponseEntity<List<UserSummaryResponse>> listUsers(
            @Parameter(description = "Filtro opcional de status.") @RequestParam(name = "status", required = false) String status,
            @Parameter(description = "Busca opcional por username ou nome de exibição.") @RequestParam(name = "busca", required = false) String busca) {
        LOGGER.info("Requisição mockada de listagem administrativa de usuários recebida.");
        Stream<UserSummaryResponse> users = Stream.of(
                user(1L, "admin", "Administrador", "MASTER", "ATIVO", true, 0, 0, null),
                user(2L, "guilherme", "Guilherme Ottz", "STUDENT", "ATIVO", false, 240, 2, null),
                user(3L, "ana", "Ana Clara", "STUDENT", "ATIVO", false, 90, 1, null),
                user(4L, "pedro", "Pedro Henrique", "STUDENT", "ELIMINADO", false, -120, 0,
                        Instant.parse("2026-12-10T23:59:59Z")));
        if (status != null && !status.isBlank()) {
            users = users.filter(user -> user.status().equalsIgnoreCase(status));
        }
        if (busca != null && !busca.isBlank()) {
            String term = busca.toLowerCase(Locale.ROOT);
            users = users.filter(user -> user.username().toLowerCase(Locale.ROOT).contains(term)
                    || user.nomeExibicao().toLowerCase(Locale.ROOT).contains(term));
        }
        return ResponseEntity.ok(users.toList());
    }

    @PostMapping("/users")
    @Operation(summary = "Criar usuário", description = "Retorna um estudante fictício criado pelo administrador.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Usuário mockado criado."),
            @ApiResponse(responseCode = "400", description = "Dados de cadastro inválidos."),
            @ApiResponse(responseCode = "403", description = "Acesso restrito a MASTER no contrato futuro."),
            @ApiResponse(responseCode = "409", description = "Username duplicado no contrato futuro.") })
    public ResponseEntity<UserSummaryResponse> createUser(@Valid @RequestBody AdminCreateUserRequest request) {
        LOGGER.info("Requisição mockada de criação administrativa de usuário recebida. username={}", request.username());
        return ResponseEntity.status(HttpStatus.CREATED).body(user(15L, request.username(), request.nomeExibicao(),
                "STUDENT", "ATIVO", false, 0, 1, null));
    }

    @DeleteMapping("/users/{userId}")
    @Operation(summary = "Remover usuário", description = "Simula a remoção lógica de um usuário.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Usuário removido."),
            @ApiResponse(responseCode = "400", description = "Operação inválida no contrato futuro."),
            @ApiResponse(responseCode = "403", description = "Acesso restrito a MASTER no contrato futuro."),
            @ApiResponse(responseCode = "404", description = "Usuário não encontrado no contrato futuro.") })
    public ResponseEntity<MessageResponse> deleteUser(@PathVariable("userId") long userId) {
        LOGGER.info("Requisição mockada de remoção de usuário recebida. userId={}", userId);
        return ResponseEntity.ok(new MessageResponse("Usuário removido com sucesso."));
    }

    @PostMapping("/users/{userId}/reactivate")
    @Operation(summary = "Reativar usuário", description = "Simula a reativação de um estudante eliminado.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Usuário reativado."),
            @ApiResponse(responseCode = "400", description = "Dados de reativação inválidos."),
            @ApiResponse(responseCode = "403", description = "Acesso restrito a MASTER no contrato futuro."),
            @ApiResponse(responseCode = "404", description = "Usuário não encontrado no contrato futuro."),
            @ApiResponse(responseCode = "409", description = "Usuário não está eliminado no contrato futuro.") })
    public ResponseEntity<ReactivateUserResponse> reactivateUser(@PathVariable("userId") long userId,
            @Valid @RequestBody ReactivateUserRequest request) {
        LOGGER.info("Requisição mockada de reativação recebida. userId={}", userId);
        int extraBlocks = request.bloqueiosExtras() == null ? 0 : request.bloqueiosExtras();
        UserSummaryResponse reactivated = user(userId, "usuario" + userId, "Usuário Reativado", "STUDENT",
                "ATIVO", false, 0, 1 + extraBlocks, null);
        return ResponseEntity.ok(new ReactivateUserResponse("Usuário reativado com sucesso.", reactivated));
    }

    @PostMapping("/users/{userId}/blocks")
    @Operation(summary = "Conceder bloqueios", description = "Simula a concessão de cartas de bloqueio a um usuário.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Bloqueios concedidos."),
            @ApiResponse(responseCode = "400", description = "Quantidade ou motivo inválido."),
            @ApiResponse(responseCode = "403", description = "Acesso restrito a MASTER no contrato futuro."),
            @ApiResponse(responseCode = "404", description = "Usuário não encontrado no contrato futuro.") })
    public ResponseEntity<GrantBlocksResponse> grantBlocks(@PathVariable("userId") long userId,
            @Valid @RequestBody GrantBlocksRequest request) {
        LOGGER.info("Requisição mockada de concessão de bloqueios recebida. userId={} quantidade={}",
                userId, request.quantidade());
        return ResponseEntity.ok(new GrantBlocksResponse("Bloqueios concedidos com sucesso.", 2 + request.quantidade()));
    }

    @GetMapping("/contents")
    @Operation(summary = "Listar todos os conteúdos", description = "Lista conteúdos ativos e um conteúdo removido de demonstração.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Conteúdos administrativos retornados."),
            @ApiResponse(responseCode = "403", description = "Acesso restrito a MASTER no contrato futuro.") })
    public ResponseEntity<List<ContentResponse>> listAllContents() {
        LOGGER.info("Requisição mockada de listagem administrativa de conteúdos recebida.");
        return ResponseEntity.ok(List.of(
                new ContentResponse(1L, "AOC", true, CREATED),
                new ContentResponse(2L, "ASDL", true, CREATED),
                new ContentResponse(3L, "ALC", true, CREATED),
                new ContentResponse(4L, "Cálculo I", true, CREATED),
                new ContentResponse(5L, "Engenharia de Software", true, CREATED),
                new ContentResponse(6L, "Banco de Dados I", false, CREATED)));
    }

    @PostMapping("/contents")
    @Operation(summary = "Criar conteúdo", description = "Retorna um conteúdo fictício criado pelo administrador.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Conteúdo mockado criado."),
            @ApiResponse(responseCode = "400", description = "Nome do conteúdo inválido."),
            @ApiResponse(responseCode = "403", description = "Acesso restrito a MASTER no contrato futuro."),
            @ApiResponse(responseCode = "409", description = "Nome duplicado no contrato futuro.") })
    public ResponseEntity<ContentResponse> createContent(@Valid @RequestBody CreateContentRequest request) {
        LOGGER.info("Requisição mockada de criação de conteúdo recebida. nome={}", request.nome());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ContentResponse(10L, request.nome(), true, Instant.now()));
    }

    @DeleteMapping("/contents/{contentId}")
    @Operation(summary = "Remover conteúdo", description = "Simula a remoção lógica de um conteúdo.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Conteúdo removido."),
            @ApiResponse(responseCode = "403", description = "Acesso restrito a MASTER no contrato futuro."),
            @ApiResponse(responseCode = "404", description = "Conteúdo não encontrado no contrato futuro.") })
    public ResponseEntity<MessageResponse> deleteContent(@PathVariable("contentId") long contentId) {
        LOGGER.info("Requisição mockada de remoção de conteúdo recebida. contentId={}", contentId);
        return ResponseEntity.ok(new MessageResponse("Conteúdo removido com sucesso."));
    }

    @GetMapping("/sessions")
    @Operation(summary = "Listar sessões", description = "Lista uma sessão em andamento e duas sessões finalizadas de demonstração.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Sessões mockadas retornadas."),
            @ApiResponse(responseCode = "403", description = "Acesso restrito a MASTER no contrato futuro.") })
    public ResponseEntity<List<AdminSessionResponse>> listSessions(
            @Parameter(description = "Filtro opcional pelo identificador do usuário.") @RequestParam(name = "userId", required = false) Long userId,
            @Parameter(description = "Página, iniciando em zero.") @RequestParam(name = "page", required = false) @Min(value = 0, message = "A página não pode ser negativa.") Integer page,
            @Parameter(description = "Quantidade de itens por página.") @RequestParam(name = "size", required = false) @Min(value = 1, message = "O tamanho da página deve ser maior que zero.") Integer size) {
        LOGGER.info("Requisição mockada de listagem administrativa de sessões recebida.");
        List<AdminSessionResponse> sessions = List.of(
                new AdminSessionResponse(45L, 2L, "Guilherme Ottz", "ALC", Instant.parse("2026-12-10T18:00:00Z"),
                        null, "EM_ANDAMENTO", 0, 0, 0),
                new AdminSessionResponse(44L, 3L, "Ana Clara", "AOC", Instant.parse("2026-12-09T18:00:00Z"),
                        Instant.parse("2026-12-09T18:45:00Z"), "FINALIZADA_MANUAL", 45, 0, 45),
                new AdminSessionResponse(43L, 4L, "Pedro Henrique", "ASDL", Instant.parse("2026-12-08T17:00:00Z"),
                        Instant.parse("2026-12-08T19:00:00Z"), "FINALIZADA_TIMEOUT_2H", 120, 0, 120));
        Stream<AdminSessionResponse> filtered = sessions.stream();
        if (userId != null) {
            filtered = filtered.filter(session -> session.usuarioId().equals(userId));
        }
        List<AdminSessionResponse> result = filtered.toList();
        int pageNumber = page == null ? 0 : page;
        int pageSize = size == null ? 20 : size;
        int from = Math.min(pageNumber * pageSize, result.size());
        int to = Math.min(from + pageSize, result.size());
        return ResponseEntity.ok(result.subList(from, to));
    }

    @PostMapping("/sessions/{sessionId}/force-stop")
    @Operation(summary = "Forçar encerramento de sessão", description = "Simula o encerramento administrativo de uma sessão esquecida.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Sessão encerrada de forma demonstrativa."),
            @ApiResponse(responseCode = "400", description = "Minutos mantidos ou motivo inválido."),
            @ApiResponse(responseCode = "403", description = "Acesso restrito a MASTER no contrato futuro."),
            @ApiResponse(responseCode = "404", description = "Sessão não encontrada no contrato futuro."),
            @ApiResponse(responseCode = "409", description = "Sessão não está em andamento no contrato futuro.") })
    public ResponseEntity<MessageResponse> forceStop(@PathVariable("sessionId") long sessionId,
            @Valid @RequestBody ForceStopSessionRequest request) {
        LOGGER.info("Requisição mockada de encerramento forçado recebida. sessionId={} minutosMantidos={}",
                sessionId, request.minutosMantidos());
        return ResponseEntity.ok(new MessageResponse("Sessão encerrada com ajuste demonstrativo."));
    }

    @PostMapping("/sessions/{sessionId}/remove-hours")
    @Operation(summary = "Remover horas de sessão", description = "Simula a remoção administrativa de minutos creditados.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Horas removidas de forma demonstrativa."),
            @ApiResponse(responseCode = "400", description = "Quantidade ou motivo inválido."),
            @ApiResponse(responseCode = "403", description = "Acesso restrito a MASTER no contrato futuro."),
            @ApiResponse(responseCode = "404", description = "Sessão não encontrada no contrato futuro.") })
    public ResponseEntity<RemoveHoursResponse> removeHours(@PathVariable("sessionId") long sessionId,
            @Valid @RequestBody RemoveHoursRequest request) {
        LOGGER.info("Requisição mockada de remoção de horas recebida. sessionId={} minutos={}",
                sessionId, request.minutosRemover());
        return ResponseEntity.ok(new RemoveHoursResponse("Horas removidas com sucesso.", 120));
    }

    @GetMapping("/audit-logs")
    @Operation(summary = "Consultar auditoria", description = "Retorna registros fictícios da trilha de auditoria administrativa.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Registros mockados de auditoria retornados."),
            @ApiResponse(responseCode = "403", description = "Acesso restrito a MASTER no contrato futuro.") })
    public ResponseEntity<List<AuditLogResponse>> auditLogs(
            @Parameter(description = "Página, iniciando em zero.") @RequestParam(name = "page", required = false) @Min(value = 0, message = "A página não pode ser negativa.") Integer page,
            @Parameter(description = "Quantidade de itens por página.") @RequestParam(name = "size", required = false) @Min(value = 1, message = "O tamanho da página deve ser maior que zero.") Integer size) {
        LOGGER.info("Requisição mockada de auditoria administrativa recebida.");
        List<AuditLogResponse> logs = List.of(
                new AuditLogResponse(1L, "Administrador", "Guilherme Ottz", "ADMIN_GRANT", null, null,
                        0, 1, "Reconhecimento de participação.", Instant.parse("2026-12-10T19:00:00Z")),
                new AuditLogResponse(2L, "Administrador", "Pedro Henrique", "ADMIN_REACTIVATION_RESET", null, null,
                        120, 0, "Revisão administrativa.", Instant.parse("2026-12-11T10:00:00Z")));
        int pageNumber = page == null ? 0 : page;
        int pageSize = size == null ? 20 : size;
        int from = Math.min(pageNumber * pageSize, logs.size());
        int to = Math.min(from + pageSize, logs.size());
        return ResponseEntity.ok(logs.subList(from, to));
    }

    private UserSummaryResponse user(long id, String username, String name, String profile, String status,
            boolean exempt, int balance, int blocks, Instant eliminatedAt) {
        String formatted = String.format("%dh %02dmin", balance / 60, Math.abs(balance % 60));
        return new UserSummaryResponse(id, username, name, profile, status, exempt,
                balance, formatted, blocks, eliminatedAt);
    }
}
