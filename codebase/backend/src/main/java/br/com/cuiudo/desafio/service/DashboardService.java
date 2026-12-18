package br.com.cuiudo.desafio.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.cuiudo.desafio.domain.ActiveStudySession;
import br.com.cuiudo.desafio.domain.CalendarStatusEntry;
import br.com.cuiudo.desafio.domain.ChallengeStudentRanking;
import br.com.cuiudo.desafio.domain.DailySliceDelta;
import br.com.cuiudo.desafio.domain.EliminatedChallengeStudent;
import br.com.cuiudo.desafio.domain.OnlineStudySession;
import br.com.cuiudo.desafio.domain.TopContentAggregate;
import br.com.cuiudo.desafio.domain.UserAccount;
import br.com.cuiudo.desafio.dto.auth.UserSummaryResponse;
import br.com.cuiudo.desafio.dto.dashboard.ActiveSessionResponse;
import br.com.cuiudo.desafio.dto.dashboard.CalendarDayResponse;
import br.com.cuiudo.desafio.dto.dashboard.CalendarMonthResponse;
import br.com.cuiudo.desafio.dto.dashboard.DashboardResponse;
import br.com.cuiudo.desafio.dto.dashboard.DailyGoalAchieverResponse;
import br.com.cuiudo.desafio.dto.dashboard.EliminatedStudentResponse;
import br.com.cuiudo.desafio.dto.dashboard.HourBankRankingResponse;
import br.com.cuiudo.desafio.dto.dashboard.OnlineStudentResponse;
import br.com.cuiudo.desafio.dto.dashboard.TopContentResponse;
import br.com.cuiudo.desafio.dto.dashboard.TimeoutAlertResponse;
import br.com.cuiudo.desafio.exception.DomainNotFoundException;
import br.com.cuiudo.desafio.repository.CalendarRepository;
import br.com.cuiudo.desafio.repository.StudySessionRepository;
import br.com.cuiudo.desafio.repository.StudySliceRepository;
import br.com.cuiudo.desafio.repository.UserRepository;

@Service
public class DashboardService {

    private static final int DAILY_GOAL_MINUTES = 120;

    private final UserRepository userRepository;
    private final StudySessionRepository studySessionRepository;
    private final StudySliceRepository studySliceRepository;
    private final CalendarRepository calendarRepository;
    private final StudySliceCalculator studySliceCalculator;
    private final DailyClosingService dailyClosingService;
    private final StudyTimeoutService studyTimeoutService;
    private final Clock clock;
    private final int maxSessionMinutes;

    public DashboardService(
            UserRepository userRepository,
            StudySessionRepository studySessionRepository,
            StudySliceRepository studySliceRepository,
            CalendarRepository calendarRepository,
            StudySliceCalculator studySliceCalculator,
            DailyClosingService dailyClosingService,
            StudyTimeoutService studyTimeoutService,
            Clock clock,
            @Value("${app.study.max-session-minutes:120}") int maxSessionMinutes) {
        this.userRepository = userRepository;
        this.studySessionRepository = studySessionRepository;
        this.studySliceRepository = studySliceRepository;
        this.calendarRepository = calendarRepository;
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
    public DashboardResponse getDashboard(Long userId, Integer year, Integer month) {
        // Fecha primeiro os dias pendentes para aplicar bloqueios/eliminações antes da Home.
        dailyClosingService.runPendingDailyClosings();
        // Depois, recupera sessões cujo limite de duas horas venceu durante períodos ociosos.
        studyTimeoutService.processExpiredSessions();

        Instant now = Instant.now(clock).truncatedTo(ChronoUnit.SECONDS);
        LocalDate today = now.atZone(ChallengeDateUtils.OFFICIAL_ZONE).toLocalDate();
        int selectedYear = year == null ? today.getYear() : year;
        int selectedMonth = month == null ? today.getMonthValue() : month;
        YearMonth selectedMonthValue = YearMonth.of(selectedYear, selectedMonth);

        UserAccount user = userRepository.findActiveById(userId)
                .orElseThrow(() -> new DomainNotFoundException("Usuário não encontrado."));
        ActiveStudySession ownActiveSession = studySessionRepository.findActiveByUserId(userId).orElse(null);

        ActiveSessionResponse activeSessionResponse = ownActiveSession == null
                ? null
                : toActiveSessionResponse(ownActiveSession, now);

        var pendingTimeoutAlert = studySessionRepository.findPendingTimeoutAlertByUserId(userId)
                .map(alert -> new TimeoutAlertResponse(
                        alert.sessionId(),
                        alert.contentName(),
                        alert.totalCreditedMinutes(),
                        "Sua sessão de estudo em " + alert.contentName()
                                + " atingiu o limite máximo de 2 horas e foi encerrada automaticamente ("
                                + TimeFormatUtils.formatHoursMinutes(alert.totalCreditedMinutes())
                                + " registrados). Caso deseje continuar estudando, inicie uma nova sessão."))
                .orElse(null);

        List<CalendarStatusEntry> closedEntries = calendarRepository.findClosedDaysByUserAndMonth(
                userId,
                selectedMonthValue.atDay(1).toString(),
                selectedMonthValue.atEndOfMonth().toString());
        Map<LocalDate, CalendarStatusEntry> closedByDate = new HashMap<>();
        for (CalendarStatusEntry entry : closedEntries) {
            closedByDate.put(entry.referenceDate(), entry);
        }

        List<CalendarDayResponse> calendarDays = new ArrayList<>(selectedMonthValue.lengthOfMonth());
        for (int day = 1; day <= selectedMonthValue.lengthOfMonth(); day++) {
            LocalDate date = selectedMonthValue.atDay(day);
            CalendarStatusEntry closed = closedByDate.get(date);
            if (closed != null) {
                calendarDays.add(new CalendarDayResponse(
                        date, closed.calendarStatus(), closed.studiedNetMinutes(), closed.blockConsumed()));
                continue;
            }

            if (date.equals(today) && "ATIVO".equals(user.status())) {
                int studiedToday = studySliceRepository.sumNetMinutesByUserAndDate(userId, today.toString());
                studiedToday += uncheckpointedMinutesForDate(ownActiveSession, now, today);
                String status = studiedToday >= DAILY_GOAL_MINUTES ? "VERDE" : "EM_ABERTO";
                calendarDays.add(new CalendarDayResponse(date, status, studiedToday, false));
            } else {
                calendarDays.add(new CalendarDayResponse(date, "NEUTRO", 0, false));
            }
        }

        List<TopContentResponse> topContents = toTopContentResponses(
                studySliceRepository.findTop3ContentsByUser(userId));
        List<OnlineStudentResponse> onlineStudents = toOnlineStudentResponses(
                studySessionRepository.findAllActiveWithUserAndContent(), now);

        List<ChallengeStudentRanking> activeChallengeStudents =
                userRepository.findActiveChallengeStudentsForRanking();
        List<HourBankRankingResponse> hourBankRanking = toHourBankRankingResponses(activeChallengeStudents);
        List<DailyGoalAchieverResponse> dailyGoalAchievers = toDailyGoalAchieverResponses(
                activeChallengeStudents, today, now);
        List<EliminatedStudentResponse> eliminatedStudents = toEliminatedStudentResponses(
                userRepository.findEliminatedChallengeStudents());

        UserSummaryResponse userSummary = UserSummaryMapper.toResponse(user);
        return new DashboardResponse(
                userSummary,
                activeSessionResponse,
                pendingTimeoutAlert,
                new CalendarMonthResponse(selectedYear, selectedMonth, List.copyOf(calendarDays)),
                topContents,
                onlineStudents,
                dailyGoalAchievers,
                hourBankRanking,
                eliminatedStudents);
    }

    private List<HourBankRankingResponse> toHourBankRankingResponses(
            List<ChallengeStudentRanking> students) {
        List<HourBankRankingResponse> result = new ArrayList<>(students.size());
        int position = 1;
        for (ChallengeStudentRanking student : students) {
            result.add(new HourBankRankingResponse(
                    position++,
                    student.userId(),
                    student.displayName(),
                    student.balanceMinutes(),
                    TimeFormatUtils.formatHoursMinutes(student.balanceMinutes()),
                    student.blockCards()));
        }
        return List.copyOf(result);
    }

    private List<DailyGoalAchieverResponse> toDailyGoalAchieverResponses(
            List<ChallengeStudentRanking> activeStudents, LocalDate today, Instant now) {
        Map<Long, Integer> minutesByUser = new HashMap<>(
                studySliceRepository.findNetMinutesByDateForActiveChallengeStudents(today.toString()));
        Map<Long, Integer> pendingMinutesByUser = new HashMap<>();
        Set<Long> studyingNowIds = new HashSet<>();

        for (ActiveStudySession session : studySessionRepository.findActiveSessionsForActiveChallengeStudents()) {
            studyingNowIds.add(session.userId());
            for (DailySliceDelta slice : studySliceCalculator.calculateSlices(
                    session.startedAt(), session.lastCheckpointAt(), now,
                    session.totalCreditedMinutes(), maxSessionMinutes)) {
                if (today.equals(slice.referenceDate())) {
                    pendingMinutesByUser.merge(session.userId(), slice.deltaMinutes(), Integer::sum);
                }
            }
        }

        List<DailyGoalAchieverResponse> result = new ArrayList<>();
        for (ChallengeStudentRanking student : activeStudents) {
            int totalMinutesToday = minutesByUser.getOrDefault(student.userId(), 0)
                    + pendingMinutesByUser.getOrDefault(student.userId(), 0);
            if (totalMinutesToday >= DAILY_GOAL_MINUTES) {
                result.add(new DailyGoalAchieverResponse(
                        student.userId(),
                        student.displayName(),
                        totalMinutesToday,
                        TimeFormatUtils.formatHoursMinutes(totalMinutesToday),
                        studyingNowIds.contains(student.userId())));
            }
        }

        result.sort(Comparator
                .comparingInt(DailyGoalAchieverResponse::minutosEstudadosHoje).reversed()
                .thenComparing(DailyGoalAchieverResponse::nomeExibicao, String.CASE_INSENSITIVE_ORDER));
        return List.copyOf(result);
    }

    private List<EliminatedStudentResponse> toEliminatedStudentResponses(
            List<EliminatedChallengeStudent> students) {
        return students.stream()
                .map(student -> new EliminatedStudentResponse(
                        student.userId(),
                        student.displayName(),
                        student.eliminatedAt(),
                        student.balanceMinutes(),
                        TimeFormatUtils.formatHoursMinutes(student.balanceMinutes())))
                .toList();
    }

    private ActiveSessionResponse toActiveSessionResponse(ActiveStudySession session, Instant now) {
        int elapsed = elapsedMinutes(session.startedAt(), now);
        return new ActiveSessionResponse(
                session.id(),
                session.contentId(),
                session.contentName(),
                session.startedAt(),
                session.startedAt().plus(maxSessionMinutes, ChronoUnit.MINUTES),
                elapsed,
                TimeFormatUtils.formatHHMM(elapsed));
    }

    private List<OnlineStudentResponse> toOnlineStudentResponses(List<OnlineStudySession> sessions, Instant now) {
        return sessions.stream().map(session -> {
            int elapsed = elapsedMinutes(session.startedAt(), now);
            return new OnlineStudentResponse(
                    session.sessionId(),
                    session.userId(),
                    session.displayName(),
                    session.contentName(),
                    session.startedAt(),
                    elapsed,
                    TimeFormatUtils.formatHHMM(elapsed));
        }).toList();
    }

    private List<TopContentResponse> toTopContentResponses(List<TopContentAggregate> aggregates) {
        List<TopContentResponse> result = new ArrayList<>(aggregates.size());
        int position = 1;
        for (TopContentAggregate aggregate : aggregates) {
            result.add(new TopContentResponse(
                    position++,
                    aggregate.contentId(),
                    aggregate.contentName(),
                    aggregate.totalNetMinutes(),
                    TimeFormatUtils.formatHoursMinutes(aggregate.totalNetMinutes())));
        }
        return List.copyOf(result);
    }

    private int uncheckpointedMinutesForDate(ActiveStudySession session, Instant now, LocalDate date) {
        if (session == null) {
            return 0;
        }
        Instant limit = session.startedAt().plus(maxSessionMinutes, ChronoUnit.MINUTES);
        Instant target = now.isAfter(limit) ? limit : now;
        int total = 0;
        for (DailySliceDelta delta : studySliceCalculator.calculateSlices(
                session.startedAt(), session.lastCheckpointAt(), target,
                session.totalCreditedMinutes(), maxSessionMinutes)) {
            if (date.equals(delta.referenceDate())) {
                total += delta.deltaMinutes();
            }
        }
        return total;
    }

    private int elapsedMinutes(Instant startedAt, Instant now) {
        long seconds = Math.max(0, Duration.between(startedAt, now).getSeconds());
        return (int) Math.min(maxSessionMinutes, seconds / 60);
    }
}
