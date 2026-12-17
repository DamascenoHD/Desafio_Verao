package br.com.cuiudo.desafio.service;

import java.time.LocalDate;
import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.cuiudo.desafio.domain.UserAccount;
import br.com.cuiudo.desafio.dto.admin.AdminCreateUserRequest;
import br.com.cuiudo.desafio.dto.admin.GrantBlocksRequest;
import br.com.cuiudo.desafio.dto.admin.GrantBlocksResponse;
import br.com.cuiudo.desafio.dto.admin.ReactivateUserRequest;
import br.com.cuiudo.desafio.dto.admin.ReactivateUserResponse;
import br.com.cuiudo.desafio.dto.auth.UserSummaryResponse;
import br.com.cuiudo.desafio.dto.common.MessageResponse;
import br.com.cuiudo.desafio.exception.ApiException;
import br.com.cuiudo.desafio.repository.AuditRepository;
import br.com.cuiudo.desafio.repository.LedgerRepository;
import br.com.cuiudo.desafio.repository.UserRepository;

@Service
public class AdminUserService {

    private final UserRepository userRepository;
    private final LedgerRepository ledgerRepository;
    private final AuditRepository auditRepository;
    private final PasswordEncoder passwordEncoder;
    private final DailyClosingService dailyClosingService;

    public AdminUserService(UserRepository userRepository, LedgerRepository ledgerRepository,
            AuditRepository auditRepository, PasswordEncoder passwordEncoder,
            DailyClosingService dailyClosingService) {
        this.userRepository = userRepository;
        this.ledgerRepository = ledgerRepository;
        this.auditRepository = auditRepository;
        this.passwordEncoder = passwordEncoder;
        this.dailyClosingService = dailyClosingService;
    }

    public List<UserSummaryResponse> listUsers(String status, String search) {
        dailyClosingService.runPendingDailyClosings();
        return userRepository.findAllActiveFiltered(status, search).stream()
                .map(UserSummaryMapper::toResponse).toList();
    }

    @Transactional
    public UserSummaryResponse createUser(AdminCreateUserRequest request, Long adminId) {
        String username = request.username().trim();
        String displayName = request.nomeExibicao().trim();
        if (userRepository.existsActiveByUsernameIgnoreCase(username)) {
            throw ApiException.conflict("USERNAME_EM_USO", "Este nome de usuário já está em uso.");
        }

        LocalDate today = ChallengeDateUtils.todaySP();
        String now = ChallengeDateUtils.nowUtcIso();
        Long targetId;
        try {
            targetId = userRepository.insert(
                    username, displayName, passwordEncoder.encode(request.password()),
                    "STUDENT", "ATIVO", false, 0, 1,
                    ChallengeDateUtils.calculateNextBusinessDay(today).toString(),
                    ChallengeDateUtils.calculateNextBlockGrantDate(today).toString(),
                    null, now, now);
        } catch (DataIntegrityViolationException exception) {
            throw ApiException.conflict("USERNAME_EM_USO", "Este nome de usuário já está em uso.");
        }

        Long adjustmentId = auditRepository.insertAdminAdjustment(adminId, targetId, "CREATE_USER", null, null,
                null, 1, "Usuário criado pelo administrador.", now);
        ledgerRepository.insertBlockCardEntry(targetId, today.toString(), "INITIAL_GRANT", 1, 1,
                adjustmentId, "Bloqueio inicial concedido na criação administrativa.", now);
        UserAccount created = userRepository.findActiveById(targetId).orElseThrow();
        return UserSummaryMapper.toResponse(created);
    }

    @Transactional
    public MessageResponse deleteUser(Long targetUserId, Long adminId) {
        if (targetUserId.equals(adminId)) {
            throw ApiException.badRequest("OPERACAO_INVALIDA", "Você não pode remover sua própria conta.");
        }
        UserAccount target = findUser(targetUserId);
        String now = ChallengeDateUtils.nowUtcIso();
        auditRepository.insertAdminAdjustment(adminId, targetUserId, "DELETE_USER", null, null,
                null, null, "Usuário removido pelo administrador.", now);
        userRepository.closeActiveSessionByAdmin(targetUserId, now);
        if (userRepository.softDelete(targetUserId, now) == 0) {
            throw ApiException.notFound("USUARIO_NAO_ENCONTRADO", "Usuário não encontrado.");
        }
        return new MessageResponse("Usuário removido com sucesso.");
    }

    @Transactional
    public ReactivateUserResponse reactivateUser(Long targetUserId, ReactivateUserRequest request, Long adminId) {
        dailyClosingService.runPendingDailyClosings();
        UserAccount target = findUser(targetUserId);
        if (!"ELIMINADO".equals(target.status())) {
            throw ApiException.badRequest("ESTADO_INVALIDO", "Apenas usuários eliminados podem ser reativados.");
        }

        LocalDate today = ChallengeDateUtils.todaySP();
        String now = ChallengeDateUtils.nowUtcIso();
        int balanceAfter = Math.max(0, target.balanceMinutes());
        int balanceDelta = balanceAfter - target.balanceMinutes();
        int extraBlocks = request.bloqueiosExtras() == null ? 0 : request.bloqueiosExtras();
        int blocksAfter = target.blockCards() + extraBlocks;

        Long adjustmentId = auditRepository.insertAdminAdjustment(
                adminId, targetUserId, "REACTIVATE_USER", null, null,
                balanceDelta == 0 ? null : balanceDelta, extraBlocks,
                request.motivo().trim(), now);

        userRepository.updateStatusAndBalance(targetUserId, "ATIVO", balanceAfter, blocksAfter,
                ChallengeDateUtils.calculateNextBusinessDay(today).toString(),
                ChallengeDateUtils.calculateNextBlockGrantDate(today).toString(), null, now);

        if (balanceDelta > 0) {
            ledgerRepository.insertHourEntry(targetUserId, today.toString(), "ADMIN_REACTIVATION_RESET",
                    balanceDelta, balanceAfter, null, adjustmentId,
                    "Saldo negativo zerado durante reativação administrativa.", now);
        }
        if (extraBlocks > 0) {
            ledgerRepository.insertBlockCardEntry(targetUserId, today.toString(), "ADMIN_GRANT",
                    extraBlocks, blocksAfter, adjustmentId,
                    "Bloqueios extras concedidos durante reativação administrativa.", now);
        }

        UserAccount reactivated = findUser(targetUserId);
        return new ReactivateUserResponse("Usuário reativado com sucesso.", UserSummaryMapper.toResponse(reactivated));
    }

    @Transactional
    public GrantBlocksResponse grantBlockCards(Long targetUserId, GrantBlocksRequest request, Long adminId) {
        dailyClosingService.runPendingDailyClosings();
        UserAccount target = findUser(targetUserId);
        if (!"STUDENT".equals(target.role()) || target.challengeExempt()) {
            throw ApiException.badRequest("USUARIO_ISENTO", "Não é permitido conceder bloqueios a este usuário.");
        }
        int newBalance = target.blockCards() + request.quantidade();
        String now = ChallengeDateUtils.nowUtcIso();
        Long adjustmentId = auditRepository.insertAdminAdjustment(
                adminId, targetUserId, "GRANT_BLOCK_CARDS", null, null,
                null, request.quantidade(), request.motivo().trim(), now);
        userRepository.updateBlockCards(targetUserId, newBalance, now);
        ledgerRepository.insertBlockCardEntry(targetUserId, ChallengeDateUtils.todaySP().toString(),
                "ADMIN_GRANT", request.quantidade(), newBalance, adjustmentId,
                request.motivo().trim(), now);
        return new GrantBlocksResponse("Bloqueios concedidos com sucesso.", newBalance);
    }

    private UserAccount findUser(Long userId) {
        return userRepository.findActiveById(userId)
                .orElseThrow(() -> ApiException.notFound("USUARIO_NAO_ENCONTRADO", "Usuário não encontrado."));
    }
}
