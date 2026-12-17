package br.com.cuiudo.desafio.service;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.locks.ReentrantLock;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import br.com.cuiudo.desafio.domain.DailySliceDelta;
import br.com.cuiudo.desafio.domain.StudySession;
import br.com.cuiudo.desafio.repository.ContentRepository;
import br.com.cuiudo.desafio.repository.LedgerRepository;
import br.com.cuiudo.desafio.repository.StudySessionRepository;
import br.com.cuiudo.desafio.repository.StudySliceRepository;
import br.com.cuiudo.desafio.repository.UserRepository;

@Service
public class StudyTimeoutService {

    private static final Logger LOGGER = LoggerFactory.getLogger(StudyTimeoutService.class);

    private final StudySessionRepository studySessionRepository;
    private final ContentRepository contentRepository;
    private final UserRepository userRepository;
    private final StudySliceRepository studySliceRepository;
    private final LedgerRepository ledgerRepository;
    private final StudySliceCalculator studySliceCalculator;
    private final Clock clock;
    private final int maxSessionMinutes;
    private final TransactionTemplate candidateQueryTransaction;
    private final TransactionTemplate sessionTransaction;
    private final ReentrantLock processingLock = new ReentrantLock();

    public StudyTimeoutService(
            StudySessionRepository studySessionRepository,
            ContentRepository contentRepository,
            UserRepository userRepository,
            StudySliceRepository studySliceRepository,
            LedgerRepository ledgerRepository,
            StudySliceCalculator studySliceCalculator,
            Clock clock,
            PlatformTransactionManager transactionManager,
            @Value("${app.study.max-session-minutes:120}") int maxSessionMinutes) {
        if (maxSessionMinutes <= 0) {
            throw new IllegalArgumentException("app.study.max-session-minutes deve ser maior que zero.");
        }
        this.studySessionRepository = studySessionRepository;
        this.contentRepository = contentRepository;
        this.userRepository = userRepository;
        this.studySliceRepository = studySliceRepository;
        this.ledgerRepository = ledgerRepository;
        this.studySliceCalculator = studySliceCalculator;
        this.clock = clock;
        this.maxSessionMinutes = maxSessionMinutes;
        this.candidateQueryTransaction = new TransactionTemplate(transactionManager);
        this.candidateQueryTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_NOT_SUPPORTED);
        this.sessionTransaction = new TransactionTemplate(transactionManager);
        this.sessionTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /** Encerra as sessões cujo limite de duas horas venceu até o instante atual. */
    public int processExpiredSessions() {
        return processExpiredSessionsUpTo(Instant.now(clock));
    }

    /**
     * Encerra sessões cujo limite de duas horas já venceu no instante de referência.
     * Fora de um fechamento diário, cada sessão é confirmada em transação própria
     * para não manter uma leitura SQLite aberta durante as gravações.
     */
    public int processExpiredSessionsUpTo(Instant referenceTime) {
        return processExpiredSessionsUpTo(referenceTime, false);
    }

    /**
     * Variante usada exclusivamente pelo fechamento diário: executa todas as
     * alterações na transação SQLite já aberta por DailyClosingService, garantindo
     * que o fechamento do dia e os timeouts componham uma única unidade atômica.
     */
    int processExpiredSessionsUpToWithinCurrentTransaction(Instant referenceTime) {
        return processExpiredSessionsUpTo(referenceTime, true);
    }

    private int processExpiredSessionsUpTo(Instant referenceTime, boolean withinCurrentTransaction) {
        Objects.requireNonNull(referenceTime, "referenceTime é obrigatório");
        processingLock.lock();
        try {
            Instant updatedAt = Instant.now(clock).truncatedTo(ChronoUnit.SECONDS);
            Instant cutoff = referenceTime.minus(maxSessionMinutes, ChronoUnit.MINUTES);
            // Na rotina diária, leitura e gravações permanecem na mesma transação.
            // Nos demais fluxos, a consulta fica fora das transações de escrita.
            List<StudySession> expiredSessions = withinCurrentTransaction
                    ? studySessionRepository.findExpiredActiveSessions(cutoff.toString())
                    : candidateQueryTransaction.execute(
                            status -> studySessionRepository.findExpiredActiveSessions(cutoff.toString()));
            if (expiredSessions == null || expiredSessions.isEmpty()) {
                return 0;
            }

            int finishedCount = 0;
            for (StudySession session : expiredSessions) {
                Boolean finished = withinCurrentTransaction
                        ? finishExpiredSession(session, updatedAt)
                        : sessionTransaction.execute(status -> finishExpiredSession(session, updatedAt));
                if (Boolean.TRUE.equals(finished)) {
                    finishedCount++;
                }
            }
            return finishedCount;
        } finally {
            processingLock.unlock();
        }
    }

    private boolean finishExpiredSession(StudySession session, Instant now) {
        Instant effectiveEnd = session.startedAt().plus(maxSessionMinutes, ChronoUnit.MINUTES);
        List<DailySliceDelta> slices = studySliceCalculator.calculateSlices(
                session.startedAt(),
                session.lastCheckpointAt(),
                effectiveEnd,
                session.totalCreditedMinutes(),
                maxSessionMinutes);

        int newCreditedMinutes = session.totalCreditedMinutes()
                + slices.stream().mapToInt(DailySliceDelta::deltaMinutes).sum();
        String effectiveEndIso = effectiveEnd.toString();
        String nowIso = now.toString();
        int rowsUpdated = studySessionRepository.finishSessionIfActive(
                session.id(),
                "FINALIZADA_TIMEOUT_2H",
                effectiveEndIso,
                effectiveEndIso,
                newCreditedMinutes,
                0,
                nowIso);

        if (rowsUpdated == 0) {
            // Uma finalização manual ou outro worker venceu a corrida: não creditar novamente.
            return false;
        }

        var content = contentRepository.findById(session.contentId())
                .orElseThrow(() -> new IllegalStateException(
                        "Conteúdo da sessão expirada não encontrado. sessionId=" + session.id()));
        var user = userRepository.findActiveById(session.userId())
                .orElseThrow(() -> new IllegalStateException(
                        "Usuário da sessão expirada não encontrado. sessionId=" + session.id()));

        int runningBalance = user.balanceMinutes();
        for (DailySliceDelta slice : slices) {
            int delta = slice.deltaMinutes();
            if (delta <= 0) {
                continue;
            }

            studySliceRepository.upsertSlice(
                    session.id(),
                    session.userId(),
                    session.contentId(),
                    slice.referenceDate().toString(),
                    delta,
                    nowIso);
            runningBalance += delta;
            ledgerRepository.insertHourEntry(
                    session.userId(),
                    slice.referenceDate().toString(),
                    "STUDY_CREDIT",
                    delta,
                    runningBalance,
                    session.id(),
                    null,
                    "Estudo de " + content.name() + " (encerramento automático 2h — " + delta + " min)",
                    nowIso);
        }

        userRepository.updateBalanceMinutes(session.userId(), runningBalance, nowIso);
        LOGGER.info(
                "Sessão encerrada automaticamente por atingir o limite máximo: sessionId={}, userId={}, minutosCreditados={}",
                session.id(), session.userId(), newCreditedMinutes);
        return true;
    }
}
