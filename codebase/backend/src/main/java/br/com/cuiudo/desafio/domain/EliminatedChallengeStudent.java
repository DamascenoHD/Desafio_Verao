package br.com.cuiudo.desafio.domain;

/** Dados mínimos de um aluno eliminado elegível à lista pública da Home. */
public record EliminatedChallengeStudent(
        Long userId,
        String displayName,
        String eliminatedAt,
        int balanceMinutes) {
}
