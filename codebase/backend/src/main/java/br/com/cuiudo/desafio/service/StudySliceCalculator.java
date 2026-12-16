package br.com.cuiudo.desafio.service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Component;

import br.com.cuiudo.desafio.domain.DailySliceDelta;

/**
 * Calculadora pura dos minutos ainda não creditados de uma sessão.
 * Os minutos acumulados são calculados sempre a partir do início original,
 * evitando perda de minutos na borda da meia-noite ou dupla contagem.
 */
@Component
public class StudySliceCalculator {

    private static final ZoneId OFFICIAL_ZONE = ZoneId.of("America/Sao_Paulo");
    private static final int MAX_SESSION_MINUTES = 120;

    public List<DailySliceDelta> calculateSlices(
            Instant startedAt,
            Instant lastCheckpointAt,
            Instant targetTime,
            int alreadyCreditedMinutes) {
        Objects.requireNonNull(startedAt, "startedAt é obrigatório");
        Objects.requireNonNull(lastCheckpointAt, "lastCheckpointAt é obrigatório");
        Objects.requireNonNull(targetTime, "targetTime é obrigatório");
        if (alreadyCreditedMinutes < 0 || alreadyCreditedMinutes > MAX_SESSION_MINUTES) {
            throw new IllegalArgumentException("Os minutos já creditados devem estar entre 0 e 120.");
        }

        Instant sessionLimit = startedAt.plus(MAX_SESSION_MINUTES, ChronoUnit.MINUTES);
        Instant effectiveEnd = targetTime.isAfter(sessionLimit) ? sessionLimit : targetTime;
        if (!effectiveEnd.isAfter(lastCheckpointAt)) {
            return List.of();
        }

        LocalDate checkpointDate = lastCheckpointAt.atZone(OFFICIAL_ZONE).toLocalDate();
        LocalDate effectiveEndDate = effectiveEnd.atZone(OFFICIAL_ZONE).toLocalDate();
        List<DailySliceDelta> slices = new ArrayList<>(2);

        if (checkpointDate.equals(effectiveEndDate)) {
            int delta = cumulativeMinutes(startedAt, effectiveEnd) - alreadyCreditedMinutes;
            if (delta > 0) {
                slices.add(new DailySliceDelta(effectiveEndDate, delta));
            }
            return List.copyOf(slices);
        }

        // Uma sessão tem no máximo 120 minutos, portanto cruza no máximo uma meia-noite.
        Instant midnight = checkpointDate.plusDays(1).atStartOfDay(OFFICIAL_ZONE).toInstant();
        int creditedAtMidnight = cumulativeMinutes(startedAt, midnight);
        int firstDayDelta = Math.max(0, creditedAtMidnight - alreadyCreditedMinutes);
        if (firstDayDelta > 0) {
            slices.add(new DailySliceDelta(checkpointDate, firstDayDelta));
        }

        int creditedBeforeSecondDay = alreadyCreditedMinutes + firstDayDelta;
        int secondDayDelta = cumulativeMinutes(startedAt, effectiveEnd) - creditedBeforeSecondDay;
        if (secondDayDelta > 0) {
            slices.add(new DailySliceDelta(effectiveEndDate, secondDayDelta));
        }

        return List.copyOf(slices);
    }

    private int cumulativeMinutes(Instant startedAt, Instant target) {
        long elapsedSeconds = Duration.between(startedAt, target).getSeconds();
        if (elapsedSeconds <= 0) {
            return 0;
        }
        return (int) Math.min(MAX_SESSION_MINUTES, elapsedSeconds / 60);
    }
}
