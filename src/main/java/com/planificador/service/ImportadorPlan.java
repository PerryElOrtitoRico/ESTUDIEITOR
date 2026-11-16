package com.planificador.service;

import com.planificador.model.ImportantDate;
import com.planificador.model.StudyLog;
import com.planificador.model.StudySession;
import com.planificador.model.Subject;
import java.text.Normalizer;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Convierte los eventos del .ics del planificador semanal en cambios al plan: sesiones a agregar, sesiones
 * pendientes a reemplazar, materias a crear y fechas clave a sumar. No toca los datos: devuelve qué hacer.
 */
public final class ImportadorPlan {
    private ImportadorPlan() { }

    /** quitar: ids de sesiones del plan que se reemplazan. avisos: bloques que no se pudieron leer bien. */
    public record Cambios(List<Subject> materiasNuevas, List<StudySession> agregar, List<String> quitar,
                          List<ImportantDate> fechasNuevas, List<String> avisos) {

        public boolean vacio() {
            return materiasNuevas.isEmpty() && agregar.isEmpty() && quitar.isEmpty() && fechasNuevas.isEmpty();
        }
    }

    private static final String ESTUDIO = "Estudio ";
    private static final String EXAMEN = "EXAMEN ";
    private static final String CONSULTA = "Consulta ";
    private static final String COLOR_NUEVA = "#4f46e5";
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    /** "• tema (ref), 90 min" */
    private static final Pattern ITEM = Pattern.compile("^•\\s*(.+?),\\s*(\\d+)\\s*min\\s*$");
    private static final String RESULTADO = "Resultado:";

    /**
     * @param hoy día en que se importa: lo anterior queda igual; desde hoy, las sesiones importadas que siguen
     *            pendientes se reemplazan por las del archivo
     * @param ids genera los ids nuevos (UUID en la app; fijos en los tests)
     */
    public static Cambios planear(List<LectorIcs.Evento> eventos, List<Subject> materias, List<StudySession> plan,
                                  List<StudyLog> logs, List<ImportantDate> fechas, LocalDate hoy, Supplier<String> ids) {
        List<Subject> conocidas = new ArrayList<>(materias);
        List<Subject> materiasNuevas = new ArrayList<>();
        List<StudySession> agregar = new ArrayList<>();
        List<ImportantDate> fechasNuevas = new ArrayList<>();
        List<String> avisos = new ArrayList<>();

        // Se reemplazan: importadas, de hoy en adelante, sin hacer y sin cronometrar.
        List<String> quitar = new ArrayList<>();
        Set<String> conservadas = new HashSet<>();
        for (StudySession s : plan) {
            LocalDate f = s.fecha();
            boolean pendiente = s.isFromIcs() && f != null && !f.isBefore(hoy) && !s.isCompleted()
                    && !cronometrada(s, logs);
            if (pendiente) quitar.add(s.getId());
            else conservadas.add(clave(s.getDate(), s.getSubjectId(), s.getTopicDescription()));
        }
        Set<String> fechasVistas = new HashSet<>();
        for (ImportantDate d : fechas) fechasVistas.add(d.getDate() + "|" + normalizar(d.getTitle()));

        for (LectorIcs.Evento e : eventos) {
            if (e.inicio().toLocalDate().isBefore(hoy)) continue;
            String titulo = e.titulo();
            if (titulo.startsWith(ESTUDIO)) {
                Subject m = materia(titulo.substring(ESTUDIO.length()).strip(), conocidas, materiasNuevas, ids);
                for (StudySession s : sesiones(e, m, ids, avisos)) {
                    if (conservadas.add(clave(s.getDate(), s.getSubjectId(), s.getTopicDescription()))) agregar.add(s);
                }
            } else if (titulo.startsWith(EXAMEN) || titulo.startsWith(CONSULTA)) {
                String fecha = e.inicio().toLocalDate().toString();
                if (!fechasVistas.add(fecha + "|" + normalizar(titulo))) continue;
                boolean examen = titulo.startsWith(EXAMEN);
                String resto = titulo.substring(examen ? EXAMEN.length() : CONSULTA.length()).strip();
                Subject m = examen ? materia(resto, conocidas, materiasNuevas, ids) : materiaQueEmpieza(resto, conocidas);
                fechasNuevas.add(new ImportantDate(ids.get(), titulo, m == null ? null : m.getId(), fecha,
                        examen ? "parcial" : "entrega", e.inicio().toLocalTime().format(HORA)));
            }
            // Perro, gimnasio, running, limpieza, recados, traslados: se ignoran.
        }
        return new Cambios(materiasNuevas, agregar, quitar, fechasNuevas, avisos);
    }

    /** Las sesiones de un bloque de estudio: una por viñeta, una detrás de la otra desde la hora del bloque. */
    private static List<StudySession> sesiones(LectorIcs.Evento e, Subject m, Supplier<String> ids, List<String> avisos) {
        List<StudySession> out = new ArrayList<>();
        LocalDateTime hora = e.inicio();
        String fecha = e.inicio().toLocalDate().toString();
        String[] lineas = e.descripcion().split("\n");
        for (int i = 0; i < lineas.length; i++) {
            Matcher item = ITEM.matcher(lineas[i].strip());
            if (!item.matches()) continue;
            String resultado = null;
            if (i + 1 < lineas.length && lineas[i + 1].strip().startsWith(RESULTADO)) {
                resultado = lineas[i + 1].strip().substring(RESULTADO.length()).strip();
            }
            int minutos = Integer.parseInt(item.group(2));
            out.add(new StudySession(ids.get(), fecha, hora.toLocalTime().format(HORA), m.getId(),
                    item.group(1).strip(), minutos, resultado == null || resultado.isEmpty() ? null : resultado,
                    StudySession.ORIGEN_ICS));
            hora = hora.plusMinutes(minutos);
        }
        if (out.isEmpty()) {
            int minutos = e.fin() == null ? 60 : (int) Math.max(1, Duration.between(e.inicio(), e.fin()).toMinutes());
            out.add(new StudySession(ids.get(), fecha, e.inicio().toLocalTime().format(HORA), m.getId(), "", minutos,
                    null, StudySession.ORIGEN_ICS));
            avisos.add(e.titulo() + " del " + fecha + ": no se pudieron leer los temas; queda una sola sesión de "
                    + minutos + " min sin tema.");
        }
        return out;
    }

    /** La materia con ese nombre (sin importar tildes ni mayúsculas); si no existe se crea y queda anotada. */
    private static Subject materia(String nombre, List<Subject> conocidas, List<Subject> nuevas, Supplier<String> ids) {
        for (Subject s : conocidas) {
            if (normalizar(s.getName()).equals(normalizar(nombre))) return s;
        }
        Subject nueva = new Subject(ids.get(), nombre, COLOR_NUEVA, "", "");
        conocidas.add(nueva);
        nuevas.add(nueva);
        return nueva;
    }

    /** Para "Consulta Mecánica de Fluidos – Muestra…": la materia cuyo nombre es el comienzo del texto; null si ninguna. */
    private static Subject materiaQueEmpieza(String texto, List<Subject> conocidas) {
        Subject mejor = null;
        for (Subject s : conocidas) {
            String n = normalizar(s.getName());
            if (!n.isEmpty() && normalizar(texto).startsWith(n)
                    && (mejor == null || n.length() > normalizar(mejor.getName()).length())) mejor = s;
        }
        return mejor;
    }

    /** Ya se cronometró desde la guía: hay una sesión del historial con el id "cron_<id>_…". */
    static boolean cronometrada(StudySession s, List<StudyLog> logs) {
        String prefijo = "cron_" + s.getId() + "_";
        return logs.stream().anyMatch(l -> l.getId() != null && l.getId().startsWith(prefijo));
    }

    private static String clave(String fecha, String materiaId, String tema) {
        return fecha + "|" + materiaId + "|" + normalizar(tema);
    }

    /** Sin tildes, en minúsculas y sin espacios de más. */
    static String normalizar(String s) {
        if (s == null) return "";
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).strip().replaceAll("\\s+", " ");
    }
}
