package com.planificador.service;

import com.planificador.model.StudySession;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Consultas sobre el plan de estudio por fecha: las sesiones de un día, de una semana o de un mes. */
public final class PlanEstudio {
    private PlanEstudio() { }

    /** Por fecha y hora; las que no tienen hora van al final de su día. */
    private static final Comparator<StudySession> ORDEN = Comparator
            .comparing(StudySession::getDate)
            .thenComparing(s -> s.getStartTime() == null ? "99:99" : s.getStartTime());

    /** Sesiones con fecha en [desde, hasta], ordenadas. Las que no tienen fecha válida no entran. */
    public static List<StudySession> entre(List<StudySession> plan, LocalDate desde, LocalDate hasta) {
        List<StudySession> out = new ArrayList<>();
        for (StudySession s : plan) {
            LocalDate f = s.fecha();
            if (f != null && !f.isBefore(desde) && !f.isAfter(hasta)) out.add(s);
        }
        out.sort(ORDEN);
        return out;
    }

    public static List<StudySession> delDia(List<StudySession> plan, LocalDate dia) {
        return entre(plan, dia, dia);
    }

    /** Sesiones de la semana que empieza el lunes weekStart. */
    public static List<StudySession> deLaSemana(List<StudySession> plan, LocalDate weekStart) {
        return entre(plan, weekStart, weekStart.plusDays(6));
    }

    public static List<StudySession> delMes(List<StudySession> plan, YearMonth mes) {
        return entre(plan, mes.atDay(1), mes.atEndOfMonth());
    }

    public static int minutos(List<StudySession> sesiones) {
        return sesiones.stream().mapToInt(StudySession::getDurationMinutes).sum();
    }

    /** "HH:mm" válido (00:00 a 23:59). */
    public static boolean horaValida(String texto) {
        return texto != null && texto.matches("([01]\\d|2[0-3]):[0-5]\\d");
    }
}
