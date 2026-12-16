package br.com.cuiudo.desafio.domain;

import java.time.Instant;

public record ActiveStudySession(
        Long id,
        Long userId,
        Long contentId,
        String contentName,
        Instant startedAt,
        Instant lastCheckpointAt,
        int totalCreditedMinutes) {
}
