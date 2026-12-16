package br.com.cuiudo.desafio.domain;

import java.time.Instant;

public record OnlineStudySession(
        Long sessionId,
        Long userId,
        String displayName,
        Long contentId,
        String contentName,
        Instant startedAt) {
}
