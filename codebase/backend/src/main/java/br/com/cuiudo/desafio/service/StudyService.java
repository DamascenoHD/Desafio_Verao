package br.com.cuiudo.desafio.service;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.cuiudo.desafio.domain.ActiveStudySession;
import br.com.cuiudo.desafio.domain.DailySliceDelta;
import br.com.cuiudo.desafio.domain.UserAccount;
import br.com.cuiudo.desafio.dto.study.StartStudyRequest;
import br.com.cuiudo.desafio.dto.study.StartStudyResponse;
import br.com.cuiudo.desafio.dto.study.StopStudyResponse;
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
    private static final int MAX_SESSION_MINUTES = 120;

    private final UserRepository userRepository;
    private final ContentRepository contentRepository;
    private final StudySessionRepository studySessionRepository;
    private final StudySliceRepository studySliceRepository;
    private final LedgerRepository ledgerRepository;
    private final StudySliceCalculator studySliceCalculator;
    private final Clock clock;

    public StudyService(
            UserRepository userRepository,
            ContentRepository contentRepository,
            StudySessionRepository studySessionRepository,
            StudySliceRepository studySliceRepository,
            LedgerRepository ledgerRepository,
            StudySliceCalculator studySliceCalculator,
            Clock clock) {
        this.userRepository = userRepository;
        this.contentRepository = contentRepository;
        this.studySessionRepository = studySessionRepository;
        this.studySliceRepository = studySliceRepository;
        this.ledgerRepository = ledgerRepository;
        this.studySliceCalculator = studySliceCalculator;
        this.clock = clock;
    }

    @Transactional
    public StartStudyResponse startStudy(Long userId, StartStudyRequest request) {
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
                startedAt.plus(MAX_SESSION_MINUTES, ChronoUnit.MINUTES));
    }

    @Transactional
    public StopStudyResponse stopStudy(Long userId) {
        ActiveStudySession session = studySessionRepository.findActiveByUserId(userId)
                .orElseThrow(() -> new DomainNotFoundException(
                        "Você não possui nenhuma sessão de estudo em andamento."));
        UserAccount user = userRepository.findActiveById(userId)
                .orElseThrow(() -> new DomainNotFoundException("Usuário não encontrado."));
        var content = contentRepository.findById(session.contentId())
                .orElseThrow(() -> new DomainNotFoundException("Conteúdo da sessão não encontrado."));

        Instant now = Instant.now(clock).truncatedTo(ChronoUnit.SECONDS);
        Instant sessionLimit = session.startedAt().plus(MAX_SESSION_MINUTES, ChronoUnit.MINUTES);
        Instant effectiveEnd = now.isAfter(sessionLimit) ? sessionLimit : now;

        List<DailySliceDelta> slices = studySliceCalculator.calculateSlices(
                session.startedAt(), session.lastCheckpointAt(), effectiveEnd, session.totalCreditedMinutes());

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
}
