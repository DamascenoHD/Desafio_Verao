package br.com.cuiudo.desafio.config;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import br.com.cuiudo.desafio.repository.ContentRepository;
import br.com.cuiudo.desafio.repository.UserRepository;

@Component
@Order(2)
public class DefaultContentSeeder implements ApplicationRunner {

    private static final Logger LOGGER = LoggerFactory.getLogger(DefaultContentSeeder.class);
    private static final List<String> DEFAULT_CONTENTS = List.of(
            "AOC", "ASDL", "ALC", "Cálculo I", "Engenharia de Software");

    private final ContentRepository contentRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    public DefaultContentSeeder(ContentRepository contentRepository, UserRepository userRepository, Clock clock) {
        this.contentRepository = contentRepository;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (contentRepository.countAll() > 0) {
            LOGGER.info("Catálogo de conteúdos já possui registros; carga inicial ignorada.");
            return;
        }

        Long masterId = userRepository.findFirstActiveMasterId()
                .orElseThrow(() -> new IllegalStateException(
                        "Não foi encontrado um usuário MASTER para criar o catálogo inicial de conteúdos."));
        String now = Instant.now(clock).truncatedTo(ChronoUnit.SECONDS).toString();
        DEFAULT_CONTENTS.forEach(name -> contentRepository.insert(name, masterId, now));
        LOGGER.info("Catálogo inicial carregado com {} conteúdos.", DEFAULT_CONTENTS.size());
    }
}
