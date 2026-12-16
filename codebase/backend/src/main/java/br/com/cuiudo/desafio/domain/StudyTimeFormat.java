package br.com.cuiudo.desafio.domain;

public final class StudyTimeFormat {
    private StudyTimeFormat() {
    }

    public static String formatHoursMinutes(int minutes) {
        long absolute = Math.abs((long) minutes);
        String sign = minutes < 0 ? "-" : "";
        return String.format("%s%dh %02dmin", sign, absolute / 60, absolute % 60);
    }

    public static String formatHHMM(int minutes) {
        long absolute = Math.abs((long) minutes);
        String sign = minutes < 0 ? "-" : "";
        return String.format("%s%02d:%02d", sign, absolute / 60, absolute % 60);
    }
}
