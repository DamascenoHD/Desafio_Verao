package br.com.cuiudo.desafio.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.cuiudo.desafio.domain.UserAccount;
import br.com.cuiudo.desafio.dto.auth.LoginRequest;
import br.com.cuiudo.desafio.dto.auth.LoginResponse;
import br.com.cuiudo.desafio.dto.auth.RegisterRequest;
import br.com.cuiudo.desafio.dto.auth.RegisterResponse;
import br.com.cuiudo.desafio.dto.auth.UserSummaryResponse;
import br.com.cuiudo.desafio.exception.ApiException;
import br.com.cuiudo.desafio.repository.LedgerRepository;
import br.com.cuiudo.desafio.repository.UserRepository;
import br.com.cuiudo.desafio.security.JwtTokenProvider;

@Service
public class AuthService {

    private static final Logger LOGGER = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository userRepository;
    private final LedgerRepository ledgerRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;

    public AuthService(UserRepository userRepository, LedgerRepository ledgerRepository,
            PasswordEncoder passwordEncoder, JwtTokenProvider tokenProvider) {
        this.userRepository = userRepository;
        this.ledgerRepository = ledgerRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenProvider = tokenProvider;
    }

    public LoginResponse login(LoginRequest request) {
        String username = request.username().trim();
        UserAccount user = userRepository.findActiveByUsernameIgnoreCase(username).orElse(null);
        if (user == null || "REMOVIDO".equals(user.status())
                || !passwordEncoder.matches(request.password(), user.passwordHash())) {
            LOGGER.warn("Tentativa de login recusada para username={}", username);
            throw ApiException.unauthorized("CREDENCIAIS_INVALIDAS", "Usuário ou senha inválidos.");
        }

        String token = tokenProvider.generateToken(user);
        LOGGER.info("Login realizado com sucesso. userId={} role={} status={}", user.id(), user.role(), user.status());
        return new LoginResponse(token, UserSummaryMapper.toResponse(user));
    }

    @Transactional
    public RegisterResponse register(RegisterRequest request) {
        String username = request.username().trim();
        String displayName = request.nomeExibicao().trim();
        if (userRepository.existsActiveByUsernameIgnoreCase(username)) {
            throw ApiException.conflict("USERNAME_EM_USO", "Este nome de usuário já está em uso.");
        }

        var today = ChallengeDateUtils.todaySP();
        String now = ChallengeDateUtils.nowUtcIso();
        final Long userId;
        try {
            userId = userRepository.insert(
                    username, displayName, passwordEncoder.encode(request.password()),
                    "STUDENT", "ATIVO", false, 0, 1,
                    ChallengeDateUtils.calculateNextBusinessDay(today).toString(),
                    ChallengeDateUtils.calculateNextBlockGrantDate(today).toString(),
                    null, now, now);
        } catch (DataIntegrityViolationException exception) {
            throw ApiException.conflict("USERNAME_EM_USO", "Este nome de usuário já está em uso.");
        }

        ledgerRepository.insertBlockCardEntry(userId, today.toString(), "INITIAL_GRANT", 1, 1,
                null, "Bloqueio inicial concedido no cadastro.", now);
        LOGGER.info("Cadastro de estudante concluído. userId={} username={}", userId, username);
        return new RegisterResponse(userId, username, displayName, "Cadastro realizado com sucesso.");
    }

    public UserSummaryResponse getCurrentUser(Long userId) {
        UserAccount user = userRepository.findActiveById(userId)
                .orElseThrow(() -> ApiException.unauthorized("NAO_AUTENTICADO", "Autenticação necessária ou sessão expirada."));
        return UserSummaryMapper.toResponse(user);
    }
}
