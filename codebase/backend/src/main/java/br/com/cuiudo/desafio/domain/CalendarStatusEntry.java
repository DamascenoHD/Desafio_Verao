package br.com.cuiudo.desafio.domain;

import java.time.LocalDate;

public record CalendarStatusEntry(
        LocalDate referenceDate,
        int studiedNetMinutes,
        int deductedMinutes,
        boolean blockConsumed,
        String calendarStatus,
        int closingBalanceMinutes) {
}
