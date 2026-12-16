package br.com.cuiudo.desafio.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import br.com.cuiudo.desafio.repository.UserRepository;
import br.com.cuiudo.desafio.service.ChallengeDateUtils;

@Component
@Order(1)
public class MasterUserSeeder implements ApplicationRunner {

    private static final Logger LOGGER = LoggerFactory.getLogger(MasterUserSeeder.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String username;
    private final String password;

    public MasterUserSeeder(UserRepository userRepository, PasswordEncoder passwordEncoder,
            @Value("${ADMIN_DEFAULT_USERNAME:}") String username,
            @Value("${ADMIN_DEFAULT_PASSWORD:}") String password) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.username = username;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (userRepository.existsActiveMaster()) {
            LOGGER.info("Usuário MASTER já existe; bootstrap ignorado.");
            return;
        }
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            throw new IllegalStateException(
                    "ADMIN_DEFAULT_USERNAME e ADMIN_DEFAULT_PASSWORD são obrigatórios para criar o usuário MASTER inicial.");
        }

        var today = ChallengeDateUtils.todaySP();
        String now = ChallengeDateUtils.nowUtcIso();
        userRepository.insert(
                username.trim(), "Administrador Master", passwordEncoder.encode(password),
                "MASTER", "ATIVO", true, 0, 0,
                ChallengeDateUtils.calculateNextBusinessDay(today).toString(),
                ChallengeDateUtils.calculateNextBlockGrantDate(today).toString(),
                null, now, now);
        LOGGER.info("Usuário MASTER '{}' criado pelo bootstrap inicial.", username.trim());
    }
}
