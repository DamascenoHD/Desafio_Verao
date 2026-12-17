package br.com.cuiudo.desafio.service;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.locks.ReentrantLock;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import br.com.cuiudo.desafio.domain.DailySliceDelta;
import br.com.cuiudo.desafio.domain.StudySession;
import br.com.cuiudo.desafio.domain.UserAccount;
import br.com.cuiudo.desafio.repository.CalendarRepository;
import br.com.cuiudo.desafio.repository.ContentRepository;
import br.com.cuiudo.desafio.repository.DailyJobRunRepository;
import br.com.cuiudo.desafio.repository.LedgerRepository;
import br.com.cuiudo.desafio.repository.StudySessionRepository;
import br.com.cuiudo.desafio.repository.StudySliceRepository;
import br.com.cuiudo.desafio.repository.UserRepository;

@Service
public class DailyClosingService {

    private record StudentClosingState(UserAccount user, int blockCards, LocalDate nextBlockGrantDate) {
    }

    private static final Logger LOGGER = LoggerFactory.getLogger(DailyClosingService.class);

    private final Clock clock;
    private final StudyTimeoutService studyTimeoutService;
    private final StudySliceCalculator studySliceCalculator;
    private final StudySessionRepository studySessionRepository;
    private final StudySliceRepository studySliceRepository;
    private final ContentRepository contentRepository;
    private final UserRepository userRepository;
    private final LedgerRepository ledgerRepository;
    private final CalendarRepository calendarRepository;
    private final DailyJobRunRepository dailyJobRunRepository;
    private final TransactionTemplate transactionTemplate;
    private final int maxSessionMinutes;

    private final ReentrantLock closingLock = new ReentrantLock();
    private volatile LocalDate lastVerifiedClosedDate;

    public DailyClosingService(
            Clock clock,
            StudyTimeoutService studyTimeoutService,
            StudySliceCalculator studySliceCalculator,
            StudySessionRepository studySessionRepository,
            StudySliceRepository studySliceRepository,
            ContentRepository contentRepository,
            UserRepository userRepository,
            LedgerRepository ledgerRepository,
            CalendarRepository calendarRepository,
            DailyJobRunRepository dailyJobRunRepository,
            TransactionTemplate dailyClosingTransactionTemplate,
            @Value("${app.study.max-session-minutes:120}") int maxSessionMinutes) {
        if (maxSessionMinutes <= 0) {
            throw new IllegalArgumentException("app.study.max-session-minutes deve ser maior que zero.");
        }
        this.clock = clock;
        this.studyTimeoutService = studyTimeoutService;
        this.studySliceCalculator = studySliceCalculator;
        this.studySessionRepository = studySessionRepository;
        this.studySliceRepository = studySliceRepository;
        this.contentRepository = contentRepository;
        this.userRepository = userRepository;
        this.ledgerRepository = ledgerRepository;
        this.calendarRepository = calendarRepository;
        this.dailyJobRunRepository = dailyJobRunRepository;
        this.transactionTemplate = dailyClosingTransactionTemplate;
        this.maxSessionMinutes = maxSessionMinutes;
    }

    /**
     * Fecha todos os dias pendentes até ontem em America/Sao_Paulo.
     * O cache permite retornar em O(1) quando o dia anterior já foi verificado.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public List<String> runPendingDailyClosings() {
        LocalDate yesterdaySP = yesterdaySP();
        if (isCacheCurrent(yesterdaySP)) {
            return List.of();
        }

        closingLock.lock();
        try {
            return runPendingDailyClosingsWithLock();
        } finally {
            closingLock.unlock();
        }
    }

    /**
     * Força nova leitura do SQLite. Usado pelo endpoint interno para não depender
     * do cache volátil local da instância.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public List<String> runPendingDailyClosingsForced() {
        closingLock.lock();
        try {
            invalidateCache();
            return runPendingDailyClosingsWithLock();
        } finally {
            closingLock.unlock();
        }
    }

    public void invalidateCache() {
        lastVerifiedClosedDate = null;
    }

    private List<String> runPendingDailyClosingsWithLock() {
        LocalDate yesterdaySP = yesterdaySP();
        if (isCacheCurrent(yesterdaySP)) {
            return List.of();
        }

        String lastClosedDate = dailyJobRunRepository.findLastClosedDate();
        LocalDate startDate;
        if (lastClosedDate != null) {
            startDate = LocalDate.parse(lastClosedDate).plusDays(1);
        } else {
            var earliestCreatedAt = userRepository.findEarliestNonExemptStudentCreatedAt();
            if (earliestCreatedAt.isEmpty()) {
                lastVerifiedClosedDate = yesterdaySP;
                return List.of();
            }
            startDate = Instant.parse(earliestCreatedAt.get())
                    .atZone(ChallengeDateUtils.OFFICIAL_ZONE)
                    .toLocalDate();
        }

        List<String> diasFechados = new ArrayList<>();
        for (LocalDate date = startDate; !date.isAfter(yesterdaySP); date = date.plusDays(1)) {
            String referenceDate = date.toString();
            if (dailyJobRunRepository.isDateClosed(referenceDate)) {
                continue;
            }

            LocalDate closingDate = date;
            transactionTemplate.executeWithoutResult(
                    transactionStatus -> closeSingleDayInTransaction(closingDate));
            diasFechados.add(referenceDate);
        }

        lastVerifiedClosedDate = yesterdaySP;
        return List.copyOf(diasFechados);
    }

    private void closeSingleDayInTransaction(LocalDate date) {
        Instant cutoffM = date.plusDays(1)
                .atStartOfDay(ChallengeDateUtils.OFFICIAL_ZONE)
                .toInstant();
        String cutoffMIso = cutoffM.truncatedTo(ChronoUnit.SECONDS).toString();
        String nowUtcIso = Instant.now(clock).truncatedTo(ChronoUnit.SECONDS).toString();

        // Passo 1: sessões cujo limite de duas horas venceu até a meia-noite M.
        studyTimeoutService.processExpiredSessionsUpToWithinCurrentTransaction(cutoffM);

        // Passo 2: checkpoint de sessões ainda ativas que atravessam M.
        checkpointActiveSessionsAtMidnight(cutoffM, cutoffMIso, nowUtcIso);

        // Passo 3: alunos elegíveis e concessões de ciclos vencidos antes do desconto.
        List<UserAccount> eligibleStudents = userRepository
                .findActiveChallengeStudentsCreatedOnOrBefore(cutoffMIso);
        List<StudentClosingState> updatedStudents = new ArrayList<>(eligibleStudents.size());

        for (UserAccount student : eligibleStudents) {
            int blockCards = student.blockCards();
            LocalDate nextGrant = student.nextBlockGrantDate();
            while (!nextGrant.isAfter(date)) {
                blockCards++;
                ledgerRepository.insertBlockCardEntry(
                        student.id(),
                        nextGrant.toString(),
                        "CYCLE_30_DAYS_GRANT",
                        1,
                        blockCards,
                        null,
                        "Concessão automática de 1 bloqueio (ciclo de 30 dias)",
                        nowUtcIso);
                nextGrant = nextGrant.plusDays(30);
            }
            updatedStudents.add(new StudentClosingState(student, blockCards, nextGrant));
        }

        // Passo 4: desconto, consumo de bloqueio ou eliminação, com calendário consolidado.
        for (StudentClosingState student : updatedStudents) {
            closeStudentDay(student, date, cutoffMIso, nowUtcIso);
        }

        // Passo 5: marca o dia como concluído na mesma transação dos lançamentos.
        dailyJobRunRepository.recordCompletedRun(date.toString(), nowUtcIso, eligibleStudents.size());
        LOGGER.info("Fechamento diário concluído com sucesso: referenceDate={}, alunosProcessados={}",
                date, eligibleStudents.size());
    }

    private void checkpointActiveSessionsAtMidnight(
            Instant cutoffM, String cutoffMIso, String nowUtcIso) {
        List<StudySession> sessions = studySessionRepository
                .findActiveSessionsWithCheckpointBefore(cutoffMIso);

        for (StudySession session : sessions) {
            List<DailySliceDelta> slices = studySliceCalculator.calculateSlices(
                    session.startedAt(), session.lastCheckpointAt(), cutoffM,
                    session.totalCreditedMinutes(), maxSessionMinutes);

            int runningBalance = userRepository.findActiveById(session.userId())
                    .orElseThrow(() -> new IllegalStateException(
                            "Usuário da sessão ativa não encontrado. sessionId=" + session.id()))
                    .balanceMinutes();
            int totalNewMinutes = 0;
            var content = contentRepository.findById(session.contentId())
                    .orElseThrow(() -> new IllegalStateException(
                            "Conteúdo da sessão ativa não encontrado. sessionId=" + session.id()));

            for (DailySliceDelta slice : slices) {
                int delta = slice.deltaMinutes();
                if (delta <= 0) {
                    continue;
                }
                studySliceRepository.upsertSlice(
                        session.id(), session.userId(), session.contentId(),
                        slice.referenceDate().toString(), delta, nowUtcIso);
                runningBalance += delta;
                totalNewMinutes += delta;
                ledgerRepository.insertHourEntry(
                        session.userId(),
                        slice.referenceDate().toString(),
                        "STUDY_CREDIT",
                        delta,
                        runningBalance,
                        session.id(),
                        null,
                        "Estudo de " + content.name() + " (fechamento diário — " + delta + " min)",
                        nowUtcIso);
            }

            if (totalNewMinutes > 0) {
                userRepository.updateBalanceMinutes(session.userId(), runningBalance, nowUtcIso);
            }
            int rowsUpdated = studySessionRepository.updateCheckpoint(
                    session.id(), cutoffMIso,
                    session.totalCreditedMinutes() + totalNewMinutes, nowUtcIso);
            if (rowsUpdated == 0) {
                throw new IllegalStateException(
                        "A sessão deixou de estar ativa durante o checkpoint diário. sessionId=" + session.id());
            }
        }
    }

    private void closeStudentDay(
            StudentClosingState state, LocalDate date, String cutoffMIso, String nowUtcIso) {
        UserAccount student = state.user();
        int studiedNetMinutes = studySliceRepository.sumNetMinutesByUserAndDate(student.id(), date.toString());
        boolean weekend = date.getDayOfWeek() == DayOfWeek.SATURDAY
                || date.getDayOfWeek() == DayOfWeek.SUNDAY;
        boolean beforeFirstDeduction = date.isBefore(student.firstDeductionDate());

        int currentBalance = student.balanceMinutes();
        int currentBlockCards = state.blockCards();
        int deductedMinutes = 0;
        int blockConsumed = 0;
        int closingBalance = currentBalance;
        String calendarStatus;
        String userStatus = student.status();
        String eliminatedAt = student.eliminatedAt() == null ? null : student.eliminatedAt().toString();

        if (weekend || beforeFirstDeduction) {
            calendarStatus = studiedNetMinutes >= 120 ? "VERDE" : "NEUTRO";
        } else {
            deductedMinutes = 120;
            int newBalance = currentBalance - 120;
            ledgerRepository.insertHourEntry(
                    student.id(), date.toString(), "DAILY_DEDUCTION", -120, newBalance,
                    null, null, "Desconto diário obrigatório de dia útil (-2h 00min)", nowUtcIso);

            if (newBalance < 0) {
                if (currentBlockCards >= 1) {
                    currentBlockCards--;
                    ledgerRepository.insertBlockCardEntry(
                            student.id(), date.toString(), "AUTO_CONSUME", -1, currentBlockCards,
                            null, "Bloqueio gasto automaticamente para evitar eliminação", nowUtcIso);

                    int compensation = -newBalance;
                    ledgerRepository.insertHourEntry(
                            student.id(), date.toString(), "BLOCK_CARD_COMPENSATION", compensation, 0,
                            null, null,
                            "Compensação automática por uso de 1 carta de bloqueio (saldo zerado)", nowUtcIso);
                    currentBalance = 0;
                    closingBalance = 0;
                    blockConsumed = 1;
                    calendarStatus = "VERMELHO";
                } else {
                    currentBalance = newBalance;
                    closingBalance = newBalance;
                    userStatus = "ELIMINADO";
                    eliminatedAt = date.toString();
                    // Salvaguarda para qualquer sessão remanescente após o checkpoint da meia-noite.
                    userRepository.closeActiveSessionByAdmin(student.id(), cutoffMIso, nowUtcIso);
                    calendarStatus = "CAVEIRA";
                }
            } else {
                currentBalance = newBalance;
                closingBalance = newBalance;
                calendarStatus = studiedNetMinutes >= 120 ? "VERDE" : "AMARELO";
            }
        }

        int rowsUpdated = userRepository.updateAfterDailyClosing(
                student.id(), currentBalance, currentBlockCards, userStatus,
                eliminatedAt, state.nextBlockGrantDate().toString(), nowUtcIso);
        if (rowsUpdated == 0) {
            throw new IllegalStateException(
                    "Não foi possível persistir o fechamento do aluno. userId=" + student.id());
        }

        calendarRepository.insertDailyStatus(
                student.id(), date.toString(), studiedNetMinutes, deductedMinutes,
                blockConsumed, calendarStatus, closingBalance, nowUtcIso);
    }

    private LocalDate yesterdaySP() {
        return LocalDate.now(clock.withZone(ChallengeDateUtils.OFFICIAL_ZONE)).minusDays(1);
    }

    private boolean isCacheCurrent(LocalDate yesterdaySP) {
        LocalDate cached = lastVerifiedClosedDate;
        return cached != null && !cached.isBefore(yesterdaySP);
    }
}