package br.com.cuiudo.desafio.domain;

import java.time.Instant;

public record StudySession(
        Long id,
        Long userId,
        Long contentId,
        Instant startedAt,
        Instant lastCheckpointAt,
        Instant endedAt,
        String status,
        int totalCreditedMinutes,
        int removedMinutes,
        boolean timeoutNotified) {
}
