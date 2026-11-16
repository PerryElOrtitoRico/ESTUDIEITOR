package com.planificador.service;

import com.planificador.model.StudyLog;
import com.planificador.model.StudySession;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class StudyTimeStatsTest {

    static StudyLog log(String materia, String fecha, int minutos) {
        return new StudyLog("l", materia, null, null, fecha, "10:00", minutos);
    }

    static StudySession plan(String materia, int minutos) {
        return plan(materia, minutos, "2026-10-19");
    }

    static StudySession plan(String materia, int minutos, String fecha) {
        return new StudySession("p", fecha, null, materia, "algo", minutos, null, StudySession.ORIGEN_MANUAL);
    }

    @Test
    void lunesDeLaSemana() {
        // Test: LocalDate.of(2026, 10, 19) is a Monday.
        // Input: LocalDate.of(2026, 10, 25) is a Saturday.
        // Expected: The Monday of the week containing 2026-10-25, which is 2026-10-19.
        assertEquals(LocalDate.of(2026, 10, 19), StudyTimeStats.weekStart(LocalDate.of(2026, 10, 25)));
    }

    @Test
    void minutosPorMateriaSoloDeEsaSemana() {
        // La semana va del lunes 2026-10-19 al domingo 2026-10-25.
        // Logs:
        // 1. log("s1", "2026-10-18", 100) -> Outside the week [10-19, 10-26)
        // 2. log("s1", "2026-10-19", 25) -> Inside
        // 3. log("s2", "2026-10-25", 50) -> Inside
        List<StudyLog> logs = List.of(
                log("s1", "2026-10-18", 100),
                log("s1", "2026-10-19", 25),
                log("s2", "2026-10-25", 50)
        );
        LocalDate weekStart = LocalDate.of(2026, 10, 19);
        Map<String, Integer> expected = Map.of("s1", 25, "s2", 50);
        assertEquals(expected, StudyTimeStats.minutesBySubject(logs, weekStart));
    }

    @Test
    void planeadoSumaLaGuia() {
        // Guide:
        // 1. plan("s1", 60) -> s1: 60
        // 2. plan("s1", 90) -> s1: 60 + 90 = 150
        List<StudySession> guide = List.of(
                plan("s1", 60),
                plan("s1", 90),
                plan("s1", 45, "2026-10-26") // el lunes siguiente: no cuenta
        );
        Map<String, Integer> expected = Map.of("s1", 150);
        assertEquals(expected, StudyTimeStats.plannedMinutesBySubject(guide, LocalDate.of(2026, 10, 19)));
    }

    @Test
    void comparaPlaneadoYEstudiado() {
        // Test case from specification:
        // subjectIds: ["s1", "s2"]
        // logs: [log("s1", "2026-10-20", 25)]
        // guide: [plan("s1", 60)]
        // weekStart: LocalDate.of(2026, 10, 19) (Monday)
        // Expected: List.of(new SubjectWeekTime("s1", 60, 25), new SubjectWeekTime("s2", 0, 0))
        List<String> subjectIds = List.of("s1", "s2");
        List<StudyLog> logs = List.of(log("s1", "2026-10-20", 25));
        List<StudySession> guide = List.of(plan("s1", 60));
        LocalDate weekStart = LocalDate.of(2026, 10, 19);

        List<SubjectWeekTime> result = StudyTimeStats.compareWeek(subjectIds, logs, guide, weekStart);

        assertEquals(2, result.size());
        assertEquals(new SubjectWeekTime("s1", 60, 25), result.get(0));
        assertEquals(new SubjectWeekTime("s2", 0, 0), result.get(1));
    }

    @Test
    void formatoDeMinutos() {
        // 45 minutes
        assertEquals("45 min", StudyTimeStats.formatMinutes(45));
        // 120 minutes (2 hours)
        assertEquals("2 h", StudyTimeStats.formatMinutes(120));
        // 90 minutes (1 hour 30 minutes)
        assertEquals("1 h 30 min", StudyTimeStats.formatMinutes(90));
        // 0 minutes
        assertEquals("0 min", StudyTimeStats.formatMinutes(0));
        // 60 minutes (1 hour)
        assertEquals("1 h", StudyTimeStats.formatMinutes(60));
    }
}
