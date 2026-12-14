package br.com.cuiudo.desafio.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

class ChallengeDateUtilsTest {

    @Test
    void calculatesNextBusinessDayFromFridayAndWeekend() {
        assertThat(ChallengeDateUtils.calculateNextBusinessDay(LocalDate.parse("2026-12-11")))
                .isEqualTo(LocalDate.parse("2026-12-14")); // sexta -> segunda
        assertThat(ChallengeDateUtils.calculateNextBusinessDay(LocalDate.parse("2026-12-12")))
                .isEqualTo(LocalDate.parse("2026-12-14")); // sábado -> segunda
        assertThat(ChallengeDateUtils.calculateNextBusinessDay(LocalDate.parse("2026-12-13")))
                .isEqualTo(LocalDate.parse("2026-12-14")); // domingo -> segunda
    }

    @Test
    void calculatesFollowingDayFromMondayToThursday() {
        assertThat(ChallengeDateUtils.calculateNextBusinessDay(LocalDate.parse("2026-12-07")))
                .isEqualTo(LocalDate.parse("2026-12-08"));
        assertThat(ChallengeDateUtils.calculateNextBusinessDay(LocalDate.parse("2026-12-10")))
                .isEqualTo(LocalDate.parse("2026-12-11"));
    }

    @Test
    void calculatesBlockGrantThirtyDaysAfterBaseDate() {
        assertThat(ChallengeDateUtils.calculateNextBlockGrantDate(LocalDate.parse("2026-12-13")))
                .isEqualTo(LocalDate.parse("2027-01-12"));
    }
}
