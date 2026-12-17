package br.com.cuiudo.desafio.scheduler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import br.com.cuiudo.desafio.service.DailyClosingService;

@Component
public class DailyClosingScheduler {

    private static final Logger LOGGER = LoggerFactory.getLogger(DailyClosingScheduler.class);

    private final DailyClosingService dailyClosingService;
    private final boolean runCatchupOnStartup;

    public DailyClosingScheduler(
            DailyClosingService dailyClosingService,
            @Value("${app.jobs.run-catchup-on-startup:true}") boolean runCatchupOnStartup) {
        this.dailyClosingService = dailyClosingService;
        this.runCatchupOnStartup = runCatchupOnStartup;
    }

    @Scheduled(cron = "5 0 0 * * *", zone = "America/Sao_Paulo")
    public void closePreviousDays() {
        runCatchup("agendador", true);
    }

    @EventListener(ApplicationReadyEvent.class)
    public void catchUpAfterStartup() {
        if (!runCatchupOnStartup) {
            LOGGER.info("Catch-up de fechamento diário na inicialização desabilitado pela configuração.");
            return;
        }
        runCatchup("inicialização", false);
    }

    private void runCatchup(String trigger, boolean forceDatabaseRead) {
        try {
            var closedDates = forceDatabaseRead
                    ? dailyClosingService.runPendingDailyClosingsForced()
                    : dailyClosingService.runPendingDailyClosings();
            LOGGER.info("Catch-up de fechamento diário executado por {}: diasFechados={}", trigger, closedDates);
        } catch (Exception exception) {
            LOGGER.error("Falha inesperada no fechamento diário disparado por {}.", trigger, exception);
        }
    }
}