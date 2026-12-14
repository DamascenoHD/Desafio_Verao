package br.com.cuiudo.desafio.service;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

public final class ChallengeDateUtils {

    public static final ZoneId OFFICIAL_ZONE = ZoneId.of("America/Sao_Paulo");

    private ChallengeDateUtils() {
    }

    public static LocalDate todaySP() {
        return LocalDate.now(OFFICIAL_ZONE);
    }

    public static String nowUtcIso() {
        return Instant.now().truncatedTo(ChronoUnit.SECONDS).toString();
    }

    public static LocalDate toDateSP(Instant instant) {
        return instant.atZone(OFFICIAL_ZONE).toLocalDate();
    }

    public static LocalDate calculateNextBusinessDay(LocalDate baseDate) {
        DayOfWeek day = baseDate.getDayOfWeek();
        return switch (day) {
            case MONDAY, TUESDAY, WEDNESDAY, THURSDAY -> baseDate.plusDays(1);
            case FRIDAY -> baseDate.plusDays(3);
            case SATURDAY -> baseDate.plusDays(2);
            case SUNDAY -> baseDate.plusDays(1);
        };
    }

    public static LocalDate calculateNextBlockGrantDate(LocalDate baseDate) {
        return baseDate.plusDays(30);
    }
}
