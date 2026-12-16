package br.com.cuiudo.desafio.domain;

import java.time.LocalDate;

public record DailySliceDelta(LocalDate referenceDate, int deltaMinutes) {
}
