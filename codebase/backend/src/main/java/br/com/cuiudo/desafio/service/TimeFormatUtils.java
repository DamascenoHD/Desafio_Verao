package br.com.cuiudo.desafio.service;

import br.com.cuiudo.desafio.domain.StudyTimeFormat;

public final class TimeFormatUtils {
    private TimeFormatUtils() {
    }

    public static String formatHoursMinutes(int minutes) {
        return StudyTimeFormat.formatHoursMinutes(minutes);
    }

    public static String formatHHMM(int minutes) {
        return StudyTimeFormat.formatHHMM(minutes);
    }
}
