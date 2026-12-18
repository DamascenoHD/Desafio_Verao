package br.com.cuiudo.desafio.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.cuiudo.desafio.domain.DailySliceDelta;
import br.com.cuiudo.desafio.domain.StudySession;
import br.com.cuiudo.desafio.domain.StudySessionSlice;
import br.com.cuiudo.desafio.domain.UserAccount;
import br.com.cuiudo.desafio.dto.admin.AdminSessionResponse;
import br.com.cuiudo.desafio.dto.admin.ForceStopSessionRequest;
import br.com.cuiudo.desafio.dto.admin.RemoveHoursRequest;
import br.com.cuiudo.desafio.dto.admin.RemoveHoursResponse;
import br.com.cuiudo.desafio.dto.common.MessageResponse;
import br.com.cuiudo.desafio.exception.DomainBadRequestException;
import br.com.cuiudo.desafio.exception.DomainNotFoundException;
import br.com.cuiudo.desafio.repository.AuditRepository;
import br.com.cuiudo.desafio.repository.CalendarRepository;
import br.com.cuiudo.desafio.repository.ContentRepository;
import br.com.cuiudo.desafio.repository.LedgerRepository;
import br.com.cuiudo.desafio.repository.StudySessionRepository;
import br.com.cuiudo.desafio.repository.StudySliceRepository;
import br.com.cuiudo.desafio.repository.UserRepository;

@Service
public class AdminSessionService {

    private static final Logger LOGGER = LoggerFactory.getLogger(AdminSessionService.class);

    private final StudySessionRepository studySessionRepository;
    private final StudySliceRepository studySliceRepository;
    private final CalendarRepository calendarRepository;
    private final AuditRepository auditRepository;
    private final ContentRepository contentRepository;
    private final UserRepository userRepository;
    private final LedgerRepository ledgerRepository;
    private final DailyClosingService dailyClosingService;
    private final StudyTimeoutService studyTimeoutService;
    private final StudySliceCalculator studySliceCalculator;
    private final Clock clock;
    private final int maxSessionMinutes;

    public AdminSessionService(
            StudySessionRepository studySessionRepository,
            StudySliceRepository studySliceRepository,
            CalendarRepository calendarRepository,
            AuditRepository auditRepository,
            ContentRepository contentRepository,
            UserRepository userRepository,
            LedgerRepository ledgerRepository,
            DailyClosingService dailyClosingService,
            StudyTimeoutService studyTimeoutService,
            StudySliceCalculator studySliceCalculator,
            Clock clock,
            @Value("${app.study.max-session-minutes:120}") int maxSessionMinutes) {
        this.studySessionRepository = studySessionRepository;
        this.studySliceRepository = studySliceRepository;
        this.calendarRepository = calendarRepository;
        this.auditRepository = auditRepository;
        this.contentRepository = contentRepository;
        this.userRepository = userRepository;
        this.ledgerRepository = ledgerRepository;
        this.dailyClosingService = dailyClosingService;
        this.studyTimeoutService = studyTimeoutService;
        this.studySliceCalculator = studySliceCalculator;
        this.clock = clock;
        this.maxSessionMinutes = maxSessionMinutes;
    }

    public List<AdminSessionResponse> listSessions(Long userId, int page, int size) {
        runConsistencyCatchUp();
        int normalizedPage = Math.max(0, page);
        int normalizedSize = size >= 1 && size <= 100 ? size : 50;
        long calculatedOffset = (long) normalizedPage * normalizedSize;
        int offset = (int) Math.min(Integer.MAX_VALUE, calculatedOffset);
        return studySessionRepository.findSessionsForAdmin(userId, normalizedSize, offset);
    }

    @Transactional
    public MessageResponse forceStopSession(
            Long sessionId, ForceStopSessionRequest request, Long adminUserId) {
        runConsistencyCatchUp();

        Instant nowUtc = Instant.now(clock).truncatedTo(ChronoUnit.SECONDS);
        String nowUtcIso = nowUtc.toString();
        StudySession session = findSession(sessionId);
        if (!"EM_ANDAMENTO".equals(session.status())) {
            throw new DomainBadRequestException(
                    "Apenas sessões em andamento podem ser encerradas forçadamente.");
        }

        int elapsedMinutes = (int) Math.min(maxSessionMinutes,
                Math.max(0, Duration.between(session.startedAt(), nowUtc).toSeconds() / 60));
        if (request.minutosMantidos() > elapsedMinutes) {
            throw new DomainBadRequestException("Os minutos mantidos (" + request.minutosMantidos()
                    + ") não podem ultrapassar o tempo decorrido da sessão (" + elapsedMinutes + " min).");
        }

        UserAccount user = findUser(session.userId());
        var content = contentRepository.findById(session.contentId())
                .orElseThrow(() -> new DomainNotFoundException("Conteúdo da sessão não encontrado."));

        int alreadyCredited = session.totalCreditedMinutes();
        int delta = request.minutosMantidos() - alreadyCredited;
        int newTotalCreditedMinutes = alreadyCredited;
        int newRemovedMinutes = session.removedMinutes();
        int runningBalance = user.balanceMinutes();
        List<DailySliceDelta> creditedSlices = new ArrayList<>();

        if (delta > 0) {
            Instant targetEnd = session.startedAt().plus(request.minutosMantidos(), ChronoUnit.MINUTES);
            var slices = studySliceCalculator.calculateSlices(
                    session.startedAt(), session.lastCheckpointAt(), targetEnd,
                    alreadyCredited, maxSessionMinutes);
            int calculatedDelta = slices.stream().mapToInt(DailySliceDelta::deltaMinutes).sum();
            if (calculatedDelta != delta) {
                throw new IllegalStateException("Não foi possível reconciliar as fatias de estudo da sessão "
                        + sessionId + ": esperado=" + delta + ", calculado=" + calculatedDelta);
            }
            for (var slice : slices) {
                if (slice.deltaMinutes() <= 0) {
                    continue;
                }
                studySliceRepository.upsertSlice(session.id(), session.userId(), session.contentId(),
                        slice.referenceDate().toString(), slice.deltaMinutes(), nowUtcIso);
                creditedSlices.add(slice);
                runningBalance += slice.deltaMinutes();
            }
            newTotalCreditedMinutes += delta;
        } else if (delta < 0) {
            int toRemove = -delta;
            deductFromSessionSlicesAndUpdateCalendar(session, toRemove, nowUtcIso);
            newRemovedMinutes += toRemove;
            runningBalance -= toRemove;
        }

        if (studySessionRepository.updateAfterAdminForceStop(
                sessionId, nowUtcIso, nowUtcIso, newTotalCreditedMinutes, newRemovedMinutes, nowUtcIso) == 0) {
            throw new DomainBadRequestException(
                    "Apenas sessões em andamento podem ser encerradas forçadamente.");
        }
        userRepository.updateBalanceMinutes(session.userId(), runningBalance, nowUtcIso);

        Long adjustmentId = auditRepository.insertAdminAdjustment(
                adminUserId, session.userId(), "FORCE_STOP_SESSION", sessionId, session.contentId(),
                delta, null, request.motivo().trim(), nowUtcIso);

        if (delta > 0) {
            int balanceAfterCredit = user.balanceMinutes();
            for (var slice : creditedSlices) {
                balanceAfterCredit += slice.deltaMinutes();
                ledgerRepository.insertHourEntry(session.userId(), slice.referenceDate().toString(),
                        "STUDY_CREDIT", slice.deltaMinutes(), balanceAfterCredit,
                        sessionId, adjustmentId,
                        "Encerramento administrativo de sessão (" + content.name() + ") — "
                                + request.motivo().trim(),
                        nowUtcIso);
            }
        } else if (delta < 0) {
            ledgerRepository.insertHourEntry(session.userId(), ChallengeDateUtils.toDateSP(nowUtc).toString(),
                    "ADMIN_HOUR_REMOVAL", delta, runningBalance, sessionId, adjustmentId,
                    "Encerramento administrativo de sessão (" + content.name() + ") — "
                            + request.motivo().trim(),
                    nowUtcIso);
        }

        LOGGER.info("Sessão encerrada pelo administrador. adminUserId={} userId={} sessionId={} "
                + "minutosMantidos={} deltaMinutos={} saldoAtual={}",
                adminUserId, session.userId(), sessionId, request.minutosMantidos(), delta, runningBalance);
        return new MessageResponse("Sessão encerrada pelo administrador. Foram mantidos "
                + request.minutosMantidos() + " min; saldo atualizado: "
                + TimeFormatUtils.formatHoursMinutes(runningBalance) + ".");
    }

    @Transactional
    public RemoveHoursResponse removeHours(
            Long sessionId, RemoveHoursRequest request, Long adminUserId) {
        runConsistencyCatchUp();

        Instant nowUtc = Instant.now(clock).truncatedTo(ChronoUnit.SECONDS);
        String nowUtcIso = nowUtc.toString();
        StudySession session = findSession(sessionId);
        if ("EM_ANDAMENTO".equals(session.status())) {
            throw new DomainBadRequestException(
                    "Não é possível remover horas de uma sessão em andamento. Utilize a opção Encerrar Sessão.");
        }

        int available = session.totalCreditedMinutes() - session.removedMinutes();
        int minutesToRemove = request.minutosRemover();
        if (minutesToRemove < 1 || minutesToRemove > available) {
            throw new DomainBadRequestException("A quantidade informada excede os minutos removíveis disponíveis ("
                    + available + " min).");
        }

        UserAccount user = findUser(session.userId());
        var content = contentRepository.findById(session.contentId())
                .orElseThrow(() -> new DomainNotFoundException("Conteúdo da sessão não encontrado."));
        deductFromSessionSlicesAndUpdateCalendar(session, minutesToRemove, nowUtcIso);

        int newRemovedMinutes = session.removedMinutes() + minutesToRemove;
        int newBalance = user.balanceMinutes() - minutesToRemove;
        if (studySessionRepository.updateAfterAdminRemoveHours(sessionId, newRemovedMinutes, nowUtcIso) == 0) {
            throw new DomainNotFoundException("Sessão de estudo não encontrada.");
        }
        userRepository.updateBalanceMinutes(session.userId(), newBalance, nowUtcIso);

        Long adjustmentId = auditRepository.insertAdminAdjustment(
                adminUserId, session.userId(), "REMOVE_HOURS", sessionId, session.contentId(),
                -minutesToRemove, null, request.motivo().trim(), nowUtcIso);
        ledgerRepository.insertHourEntry(session.userId(), ChallengeDateUtils.toDateSP(nowUtc).toString(),
                "ADMIN_HOUR_REMOVAL", -minutesToRemove, newBalance, sessionId, adjustmentId,
                "Remoção administrativa de horas: " + request.motivo().trim(), nowUtcIso);

        LOGGER.info("Horas removidas pelo administrador. adminUserId={} userId={} sessionId={} "
                + "minutosRemovidos={} saldoAtual={}",
                adminUserId, session.userId(), sessionId, minutesToRemove, newBalance);
        return new RemoveHoursResponse(
                "Horas removidas com sucesso. O saldo e o ranking do aluno foram atualizados.", newBalance);
    }

    private void runConsistencyCatchUp() {
        dailyClosingService.runPendingDailyClosings();
        studyTimeoutService.processExpiredSessions();
    }

    private StudySession findSession(Long sessionId) {
        return studySessionRepository.findById(sessionId)
                .orElseThrow(() -> new DomainNotFoundException("Sessão de estudo não encontrada."));
    }

    private UserAccount findUser(Long userId) {
        return userRepository.findActiveById(userId)
                .orElseThrow(() -> new DomainNotFoundException("Usuário da sessão não encontrado."));
    }

    /** Abate o saldo líquido das fatias mais recentes primeiro e corrige dias já fechados. */
    private void deductFromSessionSlicesAndUpdateCalendar(
            StudySession session, int minutesToRemove, String nowUtcIso) {
        int remainingToRemove = minutesToRemove;
        Set<String> affectedDates = new LinkedHashSet<>();

        List<StudySessionSlice> slices = studySliceRepository
                .findSlicesBySessionOrderByDateDesc(session.id());
        for (StudySessionSlice slice : slices) {
            if (remainingToRemove == 0) {
                break;
            }
            int take = Math.min(remainingToRemove, slice.availableMinutes());
            if (take <= 0) {
                continue;
            }
            int updated = studySliceRepository.addRemovedMinutesToSlice(slice.id(), take, nowUtcIso);
            if (updated == 0) {
                throw new IllegalStateException("A fatia de estudo foi alterada durante o ajuste. sliceId="
                        + slice.id());
            }
            remainingToRemove -= take;
            affectedDates.add(slice.referenceDate());
        }

        if (remainingToRemove > 0) {
            throw new IllegalStateException("As fatias da sessão " + session.id()
                    + " não possuem minutos líquidos suficientes para o ajuste.");
        }

        for (String referenceDate : affectedDates) {
            calendarRepository.findClosedDay(session.userId(), referenceDate).ifPresent(closedDay -> {
                int newNet = studySliceRepository.sumNetMinutesByUserAndDate(session.userId(), referenceDate);
                String newStatus = "VERDE".equals(closedDay.calendarStatus()) && newNet < 120
                        ? "AMARELO"
                        : closedDay.calendarStatus();
                calendarRepository.updateClosedDayAfterHourRemoval(
                        session.userId(), referenceDate, newNet, newStatus);
            });
        }
    }
}
