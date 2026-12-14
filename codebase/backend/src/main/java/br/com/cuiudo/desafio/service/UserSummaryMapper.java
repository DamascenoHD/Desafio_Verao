package br.com.cuiudo.desafio.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import br.com.cuiudo.desafio.domain.UserAccount;
import br.com.cuiudo.desafio.dto.auth.UserSummaryResponse;

public final class UserSummaryMapper {

    private UserSummaryMapper() {
    }

    public static UserSummaryResponse toResponse(UserAccount account) {
        Instant eliminatedAt = account.eliminatedAt() == null
                ? null
                : account.eliminatedAt().atStartOfDay(ChallengeDateUtils.OFFICIAL_ZONE).toInstant();
        return new UserSummaryResponse(
                account.id(), account.username(), account.displayName(), account.role(), account.status(),
                account.challengeExempt(), account.balanceMinutes(), formatMinutes(account.balanceMinutes()),
                account.blockCards(), eliminatedAt);
    }

    public static String formatMinutes(int minutes) {
        long absolute = Math.abs((long) minutes);
        String sign = minutes < 0 ? "-" : "";
        return String.format("%s%dh %02dmin", sign, absolute / 60, absolute % 60);
    }
}
