package com.planificador.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.planificador.model.ImportantDate;
import com.planificador.model.StudyLog;
import com.planificador.model.StudySession;
import com.planificador.model.Subject;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

/** Lector del .ics, importador y consultas del plan. El .ics de ejemplo copia el formato de planificador-semanal. */
class ImportadorPlanTest {

    static final ZoneId ARGENTINA = ZoneId.of("America/Argentina/Buenos_Aires");
    static final LocalDate HOY = LocalDate.of(2026, 11, 9);

    static final String ICS = String.join("\r\n",
            "BEGIN:VCALENDAR",
            "BEGIN:VEVENT",
            "UID:b3-v3@planificador-semanal",
            "DTSTART:20261109T120000Z",
            "DTEND:20261109T150000Z",
            "SUMMARY:Estudio Cálculo Numérico",
            "DESCRIPTION:• Raices de ecuaciones (Practica cap. 11)\\, 90 min\\nResultado",
            " : Programa propio de biseccion\\, coincide con fsolve\\n\\n• Sistemas lineales (Practic",
            " a cap. 12)\\, 60 min\\nResultado: Gauss propio que resuelve Ax=b",
            "BEGIN:VALARM",
            "ACTION:DISPLAY",
            "DESCRIPTION:Estudio Cálculo Numérico",
            "TRIGGER:-PT10M",
            "END:VALARM",
            "END:VEVENT",
            "BEGIN:VEVENT",
            "DTSTART:20261109T100000Z",
            "DTEND:20261109T110000Z",
            "SUMMARY:Perro (paseo largo)",
            "END:VEVENT",
            "BEGIN:VEVENT",
            "DTSTART:20261112T200000Z",
            "DTEND:20261112T210000Z",
            "SUMMARY:Consulta Mecánica de Fluidos – Muestra de parciales",
            "END:VEVENT",
            "BEGIN:VEVENT",
            "DTSTART:20261113T140000Z",
            "DTEND:20261113T160000Z",
            "SUMMARY:EXAMEN Cálculo Numérico",
            "END:VEVENT",
            "BEGIN:VEVENT",
            "DTSTART:20261114T020000Z",
            "DTEND:20261114T033000Z",
            "SUMMARY:Estudio Mecanica de fluidos",
            "DESCRIPTION:repasar lo que haga falta",
            "END:VEVENT",
            "END:VCALENDAR", "");

    static Supplier<String> ids() {
        int[] n = {0};
        return () -> "id" + (++n[0]);
    }

    static List<Subject> materias() {
        return new ArrayList<>(List.of(new Subject("mf", "Mecánica de Fluidos", "#000000", "", "")));
    }

    static ImportadorPlan.Cambios importar(List<StudySession> plan, List<StudyLog> logs, List<ImportantDate> fechas, LocalDate hoy) {
        return ImportadorPlan.planear(LectorIcs.leer(ICS, ARGENTINA), materias(), plan, logs, fechas, hoy, ids());
    }

    @Test
    void lector_despliegaDesescapaYPasaDeUtcAHoraLocal() {
        List<LectorIcs.Evento> eventos = LectorIcs.leer(ICS, ARGENTINA);

        assertEquals(5, eventos.size());
        LectorIcs.Evento e = eventos.get(0);
        assertEquals("Estudio Cálculo Numérico", e.titulo());
        assertEquals(LocalDateTime.of(2026, 11, 9, 9, 0), e.inicio()); // 12:00Z son las 9:00
        assertEquals(LocalDateTime.of(2026, 11, 9, 12, 0), e.fin());
        // La descripción es la del evento, no la de su alarma, con comas y saltos de línea reales.
        assertTrue(e.descripcion().startsWith("• Raices de ecuaciones (Practica cap. 11), 90 min\nResultado: Programa"),
                e.descripcion());
        assertEquals("", eventos.get(1).descripcion());
    }

    @Test
    void lector_fechaSinZonaYDiaEntero() {
        assertEquals(LocalDateTime.of(2026, 11, 9, 12, 0), LectorIcs.momento("20261109T120000", ARGENTINA));
        assertEquals(LocalDateTime.of(2026, 11, 9, 0, 0), LectorIcs.momento("20261109", ARGENTINA));
        assertNull(LectorIcs.momento("mañana", ARGENTINA));
        // 02:00Z del 14 es el 13 a las 23:00 en Argentina: cambia el día.
        assertEquals(LocalDateTime.of(2026, 11, 13, 23, 0), LectorIcs.momento("20261114T020000Z", ARGENTINA));
    }

    @Test
    void cadaVinetaEsUnaSesionUnaDetrasDeLaOtra() {
        ImportadorPlan.Cambios c = importar(List.of(), List.of(), List.of(), HOY);

        StudySession primera = c.agregar().get(0);
        assertEquals("2026-11-09", primera.getDate());
        assertEquals("09:00", primera.getStartTime());
        assertEquals("Raices de ecuaciones (Practica cap. 11)", primera.getTopicDescription());
        assertEquals(90, primera.getDurationMinutes());
        assertEquals("Programa propio de biseccion, coincide con fsolve", primera.getExpectedResult());
        assertTrue(primera.isFromIcs());

        StudySession segunda = c.agregar().get(1);
        assertEquals("10:30", segunda.getStartTime());
        assertEquals("Sistemas lineales (Practica cap. 12)", segunda.getTopicDescription());
        assertEquals(60, segunda.getDurationMinutes());
        assertEquals(primera.getSubjectId(), segunda.getSubjectId());
    }

    @Test
    void materias_seBuscanSinTildesNiMayusculasYLasQueFaltanSeCrean() {
        ImportadorPlan.Cambios c = importar(List.of(), List.of(), List.of(), HOY);

        assertEquals(1, c.materiasNuevas().size());
        assertEquals("Cálculo Numérico", c.materiasNuevas().get(0).getName());
        // "Mecanica de fluidos" es la materia que ya existe.
        StudySession fluidos = c.agregar().get(2);
        assertEquals("mf", fluidos.getSubjectId());
    }

    @Test
    void bloqueSinVinetas_quedaUnaSesionConLaDuracionDelBloqueYAvisa() {
        ImportadorPlan.Cambios c = importar(List.of(), List.of(), List.of(), HOY);

        StudySession s = c.agregar().get(2);
        assertEquals("2026-11-13", s.getDate());
        assertEquals("23:00", s.getStartTime());
        assertEquals(90, s.getDurationMinutes());
        assertEquals("", s.getTopicDescription());
        assertEquals(1, c.avisos().size());
        assertEquals(3, c.agregar().size()); // el perro no entra
    }

    @Test
    void examenYConsultaVanAFechasClaveSinRepetir() {
        ImportadorPlan.Cambios c = importar(List.of(), List.of(), List.of(), HOY);

        assertEquals(2, c.fechasNuevas().size());
        ImportantDate consulta = c.fechasNuevas().get(0);
        assertEquals("Consulta Mecánica de Fluidos – Muestra de parciales", consulta.getTitle());
        assertEquals("2026-11-12", consulta.getDate());
        assertEquals("mf", consulta.getSubjectId());
        ImportantDate examen = c.fechasNuevas().get(1);
        assertEquals("parcial", examen.getType());
        assertEquals("2026-11-13", examen.getDate());
        assertEquals(c.materiasNuevas().get(0).getId(), examen.getSubjectId());

        List<ImportantDate> yaEstan = List.of(new ImportantDate("f1", "examen calculo numerico", null, "2026-11-13", "parcial", null));
        assertEquals(1, importar(List.of(), List.of(), yaEstan, HOY).fechasNuevas().size());
    }

    @Test
    void loAnteriorAlDiaEnQueSeImportaNoSeToca() {
        LocalDate jueves = LocalDate.of(2026, 11, 12);
        StudySession vieja = new StudySession("v1", "2026-11-09", "09:00", "cn", "Otra cosa", 30, null, StudySession.ORIGEN_ICS);

        ImportadorPlan.Cambios c = importar(List.of(vieja), List.of(), List.of(), jueves);

        assertTrue(c.quitar().isEmpty());
        assertEquals(List.of("2026-11-13"), c.agregar().stream().map(StudySession::getDate).toList());
        assertEquals(2, c.fechasNuevas().size());
    }

    @Test
    void reimportar_reemplazaSoloLasImportadasPendientes() {
        StudySession pendiente = new StudySession("p1", "2026-11-10", "09:00", "mf", "Viejo", 60, null, StudySession.ORIGEN_ICS);
        StudySession hecha = new StudySession("h1", "2026-11-10", "10:00", "mf", "Hecha", 60, null, StudySession.ORIGEN_ICS);
        hecha.setCompleted(true);
        StudySession cronometrada = new StudySession("c1", "2026-11-10", "11:00", "mf", "Crono", 60, null, StudySession.ORIGEN_ICS);
        StudySession manual = new StudySession("m1", "2026-11-10", "12:00", "mf", "A mano", 60, null, StudySession.ORIGEN_MANUAL);
        List<StudyLog> logs = List.of(new StudyLog("cron_c1_2026-11-10_x", "mf", null, "Crono", "2026-11-10", "11:00", 40));

        ImportadorPlan.Cambios c = importar(List.of(pendiente, hecha, cronometrada, manual), logs, List.of(), HOY);

        assertEquals(List.of("p1"), c.quitar());
    }

    @Test
    void reimportar_noRepiteUnaSesionQueSeConserva() {
        ImportadorPlan.Cambios primera = importar(List.of(), List.of(), List.of(), HOY);
        List<StudySession> plan = new ArrayList<>(primera.agregar());
        plan.get(0).setCompleted(true); // "Raices de ecuaciones", hecha
        List<Subject> materias = materias();
        materias.addAll(primera.materiasNuevas());

        ImportadorPlan.Cambios segunda = ImportadorPlan.planear(LectorIcs.leer(ICS, ARGENTINA), materias, plan,
                List.of(), primera.fechasNuevas(), HOY, ids());

        assertEquals(2, segunda.quitar().size());   // las dos pendientes
        assertEquals(2, segunda.agregar().size());  // vuelven esas dos; la hecha no se repite
        assertTrue(segunda.agregar().stream().noneMatch(s -> s.getTopicDescription().startsWith("Raices")));
        assertTrue(segunda.materiasNuevas().isEmpty());
        assertTrue(segunda.fechasNuevas().isEmpty());
    }

    @Test
    void plan_delDiaDeLaSemanaYDelMesOrdenadoPorHora() {
        StudySession tarde = new StudySession("a", "2026-11-09", "17:00", "mf", "t", 30, null, "manual");
        StudySession sinHora = new StudySession("b", "2026-11-09", null, "mf", "t", 20, null, "manual");
        StudySession temprano = new StudySession("c", "2026-11-09", "09:00", "mf", "t", 60, null, "manual");
        StudySession domingo = new StudySession("d", "2026-11-15", "09:00", "mf", "t", 45, null, "manual");
        StudySession otroMes = new StudySession("e", "2026-12-01", "09:00", "mf", "t", 10, null, "manual");
        StudySession sinFecha = new StudySession("f", null, "09:00", "mf", "t", 10, null, "manual");
        List<StudySession> plan = List.of(tarde, sinHora, temprano, domingo, otroMes, sinFecha);

        assertEquals(List.of("c", "a", "b"), PlanEstudio.delDia(plan, HOY).stream().map(StudySession::getId).toList());
        assertEquals(155, PlanEstudio.minutos(PlanEstudio.deLaSemana(plan, HOY)));
        assertEquals(4, PlanEstudio.delMes(plan, YearMonth.of(2026, 11)).size());
        assertEquals("lunes", temprano.getDayOfWeek());
        assertNull(sinFecha.getDayOfWeek());
        assertTrue(PlanEstudio.horaValida("09:30"));
        assertTrue(!PlanEstudio.horaValida("9:30") && !PlanEstudio.horaValida("24:00"));
    }
}
