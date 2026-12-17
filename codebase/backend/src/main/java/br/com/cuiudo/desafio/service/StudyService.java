package br.com.cuiudo.desafio.service;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.cuiudo.desafio.domain.ActiveStudySession;
import br.com.cuiudo.desafio.domain.DailySliceDelta;
import br.com.cuiudo.desafio.domain.PendingTimeoutAlert;
import br.com.cuiudo.desafio.domain.UserAccount;
import br.com.cuiudo.desafio.dto.common.MessageResponse;
import br.com.cuiudo.desafio.dto.study.StartStudyRequest;
import br.com.cuiudo.desafio.dto.study.StartStudyResponse;
import br.com.cuiudo.desafio.dto.study.StopStudyResponse;
import br.com.cuiudo.desafio.exception.DomainBadRequestException;
import br.com.cuiudo.desafio.exception.DomainConflictException;
import br.com.cuiudo.desafio.exception.DomainForbiddenException;
import br.com.cuiudo.desafio.exception.DomainNotFoundException;
import br.com.cuiudo.desafio.repository.ContentRepository;
import br.com.cuiudo.desafio.repository.LedgerRepository;
import br.com.cuiudo.desafio.repository.StudySessionRepository;
import br.com.cuiudo.desafio.repository.StudySliceRepository;
import br.com.cuiudo.desafio.repository.UserRepository;

@Service
public class StudyService {

    private static final Logger LOGGER = LoggerFactory.getLogger(StudyService.class);

    private final UserRepository userRepository;
    private final ContentRepository contentRepository;
    private final StudySessionRepository studySessionRepository;
    private final StudySliceRepository studySliceRepository;
    private final LedgerRepository ledgerRepository;
    private final StudySliceCalculator studySliceCalculator;
    private final DailyClosingService dailyClosingService;
    private final StudyTimeoutService studyTimeoutService;
    private final Clock clock;
    private final int maxSessionMinutes;

    public StudyService(
            UserRepository userRepository,
            ContentRepository contentRepository,
            StudySessionRepository studySessionRepository,
            StudySliceRepository studySliceRepository,
            LedgerRepository ledgerRepository,
            StudySliceCalculator studySliceCalculator,
            DailyClosingService dailyClosingService,
            StudyTimeoutService studyTimeoutService,
            Clock clock,
            @Value("${app.study.max-session-minutes:120}") int maxSessionMinutes) {
        this.userRepository = userRepository;
        this.contentRepository = contentRepository;
        this.studySessionRepository = studySessionRepository;
        this.studySliceRepository = studySliceRepository;
        this.ledgerRepository = ledgerRepository;
        this.studySliceCalculator = studySliceCalculator;
        this.dailyClosingService = dailyClosingService;
        this.studyTimeoutService = studyTimeoutService;
        this.clock = clock;
        if (maxSessionMinutes <= 0) {
            throw new IllegalArgumentException("app.study.max-session-minutes deve ser maior que zero.");
        }
        this.maxSessionMinutes = maxSessionMinutes;
    }

    @Transactional
    public StartStudyResponse startStudy(Long userId, StartStudyRequest request) {
        dailyClosingService.runPendingDailyClosings();
        // Catch-up antes da verificação de unicidade libera o usuário cuja sessão venceu.
        studyTimeoutService.processExpiredSessions();

        UserAccount user = userRepository.findActiveById(userId)
                .orElseThrow(() -> new DomainNotFoundException("Usuário não encontrado."));
        if ("ELIMINADO".equals(user.status())) {
            throw new DomainForbiddenException(
                    "Você foi eliminado do desafio e não pode iniciar novas sessões de estudo.");
        }
        if (!"ATIVO".equals(user.status())) {
            throw new DomainForbiddenException("Somente usuários ativos podem iniciar sessões de estudo.");
        }

        long contentId = request.contentId().longValue();
        var content = contentRepository.findActiveById(contentId)
                .orElseThrow(() -> new DomainNotFoundException("Conteúdo não encontrado ou inativo."));

        if (studySessionRepository.findActiveByUserId(userId).isPresent()) {
            throw new DomainConflictException("Você já possui uma sessão de estudo em andamento.");
        }

        Instant startedAt = Instant.now(clock).truncatedTo(ChronoUnit.SECONDS);
        String startedAtIso = startedAt.toString();
        Long sessionId;
        try {
            sessionId = studySessionRepository.insertActive(userId, contentId, startedAtIso);
        } catch (DataIntegrityViolationException exception) {
            // O índice único parcial é a garantia final contra duas requisições simultâneas.
            if (studySessionRepository.findActiveByUserId(userId).isPresent()) {
                throw new DomainConflictException("Você já possui uma sessão de estudo em andamento.");
            }
            throw exception;
        }

        LOGGER.info("Sessão de estudo iniciada. userId={} sessionId={} contentId={}", userId, sessionId, contentId);
        return new StartStudyResponse(
                sessionId,
                contentId,
                content.name(),
                startedAt,
                startedAt.plus(maxSessionMinutes, ChronoUnit.MINUTES));
    }

    @Transactional
    public StopStudyResponse stopStudy(Long userId) {
        dailyClosingService.runPendingDailyClosings();
        // O catch-up também prevalece sobre o encerramento manual no instante do limite.
        studyTimeoutService.processExpiredSessions();
        ActiveStudySession session = studySessionRepository.findActiveByUserId(userId).orElse(null);
        if (session == null) {
            return pendingTimeoutStopResponse(userId)
                    .orElseThrow(() -> new DomainNotFoundException(
                            "Você não possui nenhuma sessão de estudo em andamento."));
        }

        Instant now = Instant.now(clock).truncatedTo(ChronoUnit.SECONDS);
        Instant sessionLimit = session.startedAt().plus(maxSessionMinutes, ChronoUnit.MINUTES);
        if (!now.isBefore(sessionLimit)) {
            // Fecha novamente se o limite foi alcançado entre o primeiro catch-up e esta leitura.
            studyTimeoutService.processExpiredSessions();
            session = studySessionRepository.findActiveByUserId(userId).orElse(null);
            if (session == null) {
                return pendingTimeoutStopResponse(userId)
                        .orElseThrow(() -> new DomainNotFoundException(
                                "Você não possui nenhuma sessão de estudo em andamento."));
            }
        }

        UserAccount user = userRepository.findActiveById(userId)
                .orElseThrow(() -> new DomainNotFoundException("Usuário não encontrado."));
        var content = contentRepository.findById(session.contentId())
                .orElseThrow(() -> new DomainNotFoundException("Conteúdo da sessão não encontrado."));

        Instant effectiveEnd = now.isAfter(sessionLimit) ? sessionLimit : now;
        List<DailySliceDelta> slices = studySliceCalculator.calculateSlices(
                session.startedAt(),
                session.lastCheckpointAt(),
                effectiveEnd,
                session.totalCreditedMinutes(),
                maxSessionMinutes);

        int totalNewMinutes = 0;
        int runningBalance = user.balanceMinutes();
        String nowIso = now.toString();
        for (DailySliceDelta slice : slices) {
            int delta = slice.deltaMinutes();
            if (delta <= 0) {
                continue;
            }
            studySliceRepository.upsertSlice(
                    session.id(), userId, session.contentId(), slice.referenceDate().toString(), delta, nowIso);
            runningBalance += delta;
            totalNewMinutes += delta;
            ledgerRepository.insertHourEntry(
                    userId,
                    slice.referenceDate().toString(),
                    "STUDY_CREDIT",
                    delta,
                    runningBalance,
                    session.id(),
                    null,
                    "Estudo de " + content.name() + " (" + delta + " min)",
                    nowIso);
        }

        if (totalNewMinutes > 0) {
            userRepository.updateBalanceMinutes(userId, runningBalance, nowIso);
        }

        int totalCreditedMinutes = session.totalCreditedMinutes() + totalNewMinutes;
        int updated = studySessionRepository.finishSession(
                session.id(),
                "FINALIZADA_MANUAL",
                effectiveEnd.toString(),
                effectiveEnd.toString(),
                totalCreditedMinutes,
                nowIso);
        if (updated == 0) {
            throw new DomainConflictException("A sessão já foi finalizada por outra operação.");
        }

        String message = totalNewMinutes > 0
                ? "Sessão finalizada com sucesso! +" + TimeFormatUtils.formatHoursMinutes(totalNewMinutes)
                        + " creditados no seu banco de horas."
                : "Sessão finalizada. Como durou menos de 1 minuto completo, nenhum minuto foi contabilizado.";
        LOGGER.info("Sessão de estudo finalizada. userId={} sessionId={} creditedMinutes={} status=FINALIZADA_MANUAL",
                userId, session.id(), totalNewMinutes);

        return new StopStudyResponse(
                session.id(), "FINALIZADA_MANUAL", totalNewMinutes, runningBalance, message);
    }

    @Transactional
    public MessageResponse acknowledgeTimeout(Long userId, Long sessionId) {
        var session = studySessionRepository.findById(sessionId)
                .orElseThrow(() -> new DomainNotFoundException("Sessão de estudo não encontrada."));
        if (!session.userId().equals(userId)) {
            throw new DomainForbiddenException(
                    "Você não possui permissão para confirmar o alerta desta sessão.");
        }
        if (!"FINALIZADA_TIMEOUT_2H".equals(session.status())) {
            throw new DomainBadRequestException("Esta sessão não foi encerrada por limite de tempo.");
        }

        String nowIso = Instant.now(clock).truncatedTo(ChronoUnit.SECONDS).toString();
        // UPDATE idempotente: zero linhas também significa que a confirmação já ocorreu.
        studySessionRepository.markTimeoutNotified(sessionId, userId, nowIso);
        LOGGER.info("Aviso de timeout confirmado. userId={} sessionId={}", userId, sessionId);
        return new MessageResponse("Aviso de encerramento confirmado com sucesso.");
    }

    private java.util.Optional<StopStudyResponse> pendingTimeoutStopResponse(Long userId) {
        return studySessionRepository.findPendingTimeoutAlertByUserId(userId)
                .map(alert -> toTimeoutStopResponse(userId, alert));
    }

    private StopStudyResponse toTimeoutStopResponse(Long userId, PendingTimeoutAlert alert) {
        UserAccount user = userRepository.findActiveById(userId)
                .orElseThrow(() -> new DomainNotFoundException("Usuário não encontrado."));
        int credited = alert.totalCreditedMinutes();
        String message = "Sessão encerrada automaticamente ao atingir o limite de 2 horas. "
                + TimeFormatUtils.formatHoursMinutes(credited) + " registrados no seu banco de horas.";
        return new StopStudyResponse(
                alert.sessionId(), "FINALIZADA_TIMEOUT_2H", credited, user.balanceMinutes(), message);
    }
}
