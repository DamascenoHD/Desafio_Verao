package br.com.cuiudo.desafio.domain;

/** Dados mínimos de um aluno ativo elegível ao ranking público do desafio. */
public record ChallengeStudentRanking(
        Long userId,
        String displayName,
        int balanceMinutes,
        int blockCards) {
}
