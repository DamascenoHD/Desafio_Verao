package br.com.cuiudo.desafio.scheduler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import br.com.cuiudo.desafio.service.StudyTimeoutService;

@Component
@ConditionalOnProperty(name = "app.study.scheduling-enabled", havingValue = "true", matchIfMissing = true)
public class StudyTimeoutScheduler {

    private static final Logger LOGGER = LoggerFactory.getLogger(StudyTimeoutScheduler.class);

    private final StudyTimeoutService studyTimeoutService;

    public StudyTimeoutScheduler(StudyTimeoutService studyTimeoutService) {
        this.studyTimeoutService = studyTimeoutService;
    }

    @Scheduled(fixedDelayString = "${app.study.timeout-check-ms:30000}")
    public void checkExpiredSessions() {
        try {
            studyTimeoutService.processExpiredSessions();
        } catch (Exception exception) {
            LOGGER.error("Falha inesperada ao processar encerramentos automáticos de sessões.", exception);
        }
    }
}
