package br.com.cuiudo.desafio.domain;

public record StudyContent(
        Long id,
        String name,
        boolean active,
        Long createdByUserId,
        String createdAt,
        String deletedAt) {
}
