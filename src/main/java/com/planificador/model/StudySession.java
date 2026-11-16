package com.planificador.model;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/**
 * Una sesión planeada del plan de estudio: tiene fecha (ya no es una grilla semanal que se repite), hora, materia,
 * tema, minutos y resultado esperado. Se guarda en {@code plan/<id>.json}.
 */
public class StudySession {
    public static final String ORIGEN_ICS = "ics";
    public static final String ORIGEN_MANUAL = "manual";
    private static final String[] DIAS = {"lunes", "martes", "miercoles", "jueves", "viernes", "sabado", "domingo"};

    private String id;
    private String date;            // AAAA-MM-DD
    private String startTime;       // HH:mm en hora local; null = sin hora (va al final del día)
    private String subjectId;
    private String topicDescription;
    private int durationMinutes;
    private String expectedResult;  // resultado esperado; puede ser null
    private boolean completed;      // queda en esa fecha: no vence al cambiar la semana
    private String origin;          // "ics" (importada) o "manual"

    public StudySession(String id, String date, String startTime, String subjectId, String topicDescription,
                        int durationMinutes, String expectedResult, String origin) {
        this.id = id;
        this.date = date;
        this.startTime = startTime;
        this.subjectId = subjectId;
        this.topicDescription = topicDescription;
        this.durationMinutes = durationMinutes;
        this.expectedResult = expectedResult;
        this.origin = origin;
    }

    public String getId() { return id; }
    public String getDate() { return date; }
    public String getStartTime() { return startTime; }
    public String getSubjectId() { return subjectId; }
    public String getTopicDescription() { return topicDescription; }
    public int getDurationMinutes() { return durationMinutes; }
    public String getExpectedResult() { return expectedResult; }
    public String getOrigin() { return origin; }
    public boolean isFromIcs() { return ORIGEN_ICS.equals(origin); }
    public boolean isCompleted() { return completed; }

    /** La fecha como LocalDate; null si falta o está mal escrita. */
    public LocalDate fecha() {
        try {
            return date == null ? null : LocalDate.parse(date);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /** "lunes" … "domingo" (sin tildes) según la fecha; null si no tiene fecha válida. */
    public String getDayOfWeek() {
        LocalDate f = fecha();
        return f == null ? null : DIAS[f.getDayOfWeek().getValue() - 1];
    }

    public void setCompleted(boolean completed) { this.completed = completed; }
    public void setDate(String date) { this.date = date; }
    public void setStartTime(String startTime) { this.startTime = startTime; }
    public void setTopicDescription(String topicDescription) { this.topicDescription = topicDescription; }
    public void setDurationMinutes(int durationMinutes) { this.durationMinutes = durationMinutes; }
    public void setSubjectId(String subjectId) { this.subjectId = subjectId; }
    public void setExpectedResult(String expectedResult) { this.expectedResult = expectedResult; }
}
