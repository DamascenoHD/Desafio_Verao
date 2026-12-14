package br.com.cuiudo.desafio.domain;

import java.time.LocalDate;

public record UserAccount(
        Long id,
        String username,
        String displayName,
        String passwordHash,
        String role,
        String status,
        boolean challengeExempt,
        int balanceMinutes,
        int blockCards,
        LocalDate firstDeductionDate,
        LocalDate nextBlockGrantDate,
        LocalDate eliminatedAt,
        String createdAt,
        String updatedAt,
        String deletedAt) {
}
