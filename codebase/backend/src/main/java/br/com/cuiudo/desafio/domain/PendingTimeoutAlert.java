package br.com.cuiudo.desafio.domain;

public record PendingTimeoutAlert(
        Long sessionId,
        String contentName,
        int totalCreditedMinutes) {
}
