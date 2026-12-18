package br.com.cuiudo.desafio.domain;

/** Fatia diária creditada de uma sessão, usada em ajustes administrativos. */
public record StudySessionSlice(
        Long id,
        Long sessionId,
        Long userId,
        Long contentId,
        String referenceDate,
        int creditedMinutes,
        int removedMinutes) {

    public int availableMinutes() {
        return creditedMinutes - removedMinutes;
    }
}
