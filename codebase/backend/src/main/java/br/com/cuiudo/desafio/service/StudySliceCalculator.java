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
    private static final int DEFAULT_MAX_SESSION_MINUTES = 120;

    public List<DailySliceDelta> calculateSlices(
            Instant startedAt,
            Instant lastCheckpointAt,
            Instant targetTime,
            int alreadyCreditedMinutes) {
        return calculateSlices(
                startedAt, lastCheckpointAt, targetTime, alreadyCreditedMinutes, DEFAULT_MAX_SESSION_MINUTES);
    }

    public List<DailySliceDelta> calculateSlices(
            Instant startedAt,
            Instant lastCheckpointAt,
            Instant targetTime,
            int alreadyCreditedMinutes,
            int maxSessionMinutes) {
        Objects.requireNonNull(startedAt, "startedAt é obrigatório");
        Objects.requireNonNull(lastCheckpointAt, "lastCheckpointAt é obrigatório");
        Objects.requireNonNull(targetTime, "targetTime é obrigatório");
        if (maxSessionMinutes <= 0) {
            throw new IllegalArgumentException("O limite máximo da sessão deve ser maior que zero.");
        }
        if (alreadyCreditedMinutes < 0 || alreadyCreditedMinutes > maxSessionMinutes) {
            throw new IllegalArgumentException(
                    "Os minutos já creditados devem estar entre 0 e o limite máximo da sessão.");
        }

        Instant sessionLimit = startedAt.plus(maxSessionMinutes, ChronoUnit.MINUTES);
        Instant effectiveEnd = targetTime.isAfter(sessionLimit) ? sessionLimit : targetTime;
        if (!effectiveEnd.isAfter(lastCheckpointAt)) {
            return List.of();
        }

        LocalDate checkpointDate = lastCheckpointAt.atZone(OFFICIAL_ZONE).toLocalDate();
        LocalDate effectiveEndDate = effectiveEnd.atZone(OFFICIAL_ZONE).toLocalDate();
        List<DailySliceDelta> slices = new ArrayList<>(2);

        if (checkpointDate.equals(effectiveEndDate)) {
            int delta = cumulativeMinutes(startedAt, effectiveEnd, maxSessionMinutes) - alreadyCreditedMinutes;
            if (delta > 0) {
                slices.add(new DailySliceDelta(effectiveEndDate, delta));
            }
            return List.copyOf(slices);
        }

        // Uma sessão tem no máximo duas horas, portanto cruza no máximo uma meia-noite.
        Instant midnight = checkpointDate.plusDays(1).atStartOfDay(OFFICIAL_ZONE).toInstant();
        int creditedAtMidnight = cumulativeMinutes(startedAt, midnight, maxSessionMinutes);
        int firstDayDelta = Math.max(0, creditedAtMidnight - alreadyCreditedMinutes);
        if (firstDayDelta > 0) {
            slices.add(new DailySliceDelta(checkpointDate, firstDayDelta));
        }

        int creditedBeforeSecondDay = alreadyCreditedMinutes + firstDayDelta;
        int secondDayDelta = cumulativeMinutes(startedAt, effectiveEnd, maxSessionMinutes) - creditedBeforeSecondDay;
        if (secondDayDelta > 0) {
            slices.add(new DailySliceDelta(effectiveEndDate, secondDayDelta));
        }

        return List.copyOf(slices);
    }

    private int cumulativeMinutes(Instant startedAt, Instant target, int maxSessionMinutes) {
        long elapsedSeconds = Duration.between(startedAt, target).getSeconds();
        if (elapsedSeconds <= 0) {
            return 0;
        }
        return (int) Math.min(maxSessionMinutes, elapsedSeconds / 60);
    }
}
