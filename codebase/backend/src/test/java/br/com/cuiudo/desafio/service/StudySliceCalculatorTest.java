package br.com.cuiudo.desafio.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import br.com.cuiudo.desafio.domain.DailySliceDelta;

class StudySliceCalculatorTest {

    private final StudySliceCalculator calculator = new StudySliceCalculator();

    @Test
    void sessionOfFiftyNineSecondsDoesNotCreditMinute() {
        Instant started = Instant.parse("2026-12-10T13:00:00Z");
        assertThat(calculator.calculateSlices(
                started, started, started.plusSeconds(59), 0)).isEmpty();
    }

    @Test
    void creditsFortyFiveMinutesAndFiftySecondsWithinSameDay() {
        Instant started = Instant.parse("2026-12-10T13:00:00Z");
        List<DailySliceDelta> slices = calculator.calculateSlices(
                started, started, started.plusSeconds(45 * 60L + 50), 0);

        assertThat(slices).containsExactly(
                new DailySliceDelta(java.time.LocalDate.parse("2026-12-10"), 45));
    }

    @Test
    void splitsSessionAcrossSaoPauloMidnightWithoutLosingBoundaryMinutes() {
        Instant started = OffsetDateTime.parse("2026-12-10T23:10:30-03:00").toInstant();
        Instant ended = OffsetDateTime.parse("2026-12-11T00:40:20-03:00").toInstant();

        List<DailySliceDelta> slices = calculator.calculateSlices(started, started, ended, 0);

        assertThat(slices).containsExactly(
                new DailySliceDelta(java.time.LocalDate.parse("2026-12-10"), 49),
                new DailySliceDelta(java.time.LocalDate.parse("2026-12-11"), 40));
        assertThat(slices).extracting(DailySliceDelta::deltaMinutes).containsExactly(49, 40);
    }

    @Test
    void neverCreditsMoreThanOneHundredTwentyMinutesAcrossMidnight() {
        Instant started = OffsetDateTime.parse("2026-12-10T22:00:30-03:00").toInstant();
        Instant target = OffsetDateTime.parse("2026-12-11T01:15:00-03:00").toInstant();

        List<DailySliceDelta> slices = calculator.calculateSlices(started, started, target, 0);

        assertThat(slices).containsExactly(
                new DailySliceDelta(java.time.LocalDate.parse("2026-12-10"), 119),
                new DailySliceDelta(java.time.LocalDate.parse("2026-12-11"), 1));
        assertThat(slices).extracting(DailySliceDelta::deltaMinutes).containsExactly(119, 1);
    }

    @Test
    void resumesFromPartialCheckpointWithoutDoubleCountingPreviouslyCreditedMinutes() {
        Instant started = OffsetDateTime.parse("2026-12-10T09:00:00-03:00").toInstant();
        Instant checkpoint = OffsetDateTime.parse("2026-12-10T09:30:30-03:00").toInstant();
        Instant target = OffsetDateTime.parse("2026-12-10T10:15:20-03:00").toInstant();

        List<DailySliceDelta> slices = calculator.calculateSlices(started, checkpoint, target, 30);

        assertThat(slices).containsExactly(
                new DailySliceDelta(java.time.LocalDate.parse("2026-12-10"), 45));
    }
    @Test
    void respectsConfiguredSessionLimitWhenDifferentFromDefault() {
        Instant started = Instant.parse("2026-12-10T13:00:00Z");

        List<DailySliceDelta> slices = calculator.calculateSlices(
                started, started, started.plusSeconds(15 * 60L), 0, 10);

        assertThat(slices).containsExactly(
                new DailySliceDelta(java.time.LocalDate.parse("2026-12-10"), 10));
    }

}
