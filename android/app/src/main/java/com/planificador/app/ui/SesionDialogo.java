package com.planificador.app.ui;

import android.content.Context;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;

import com.planificador.model.StudySession;
import com.planificador.model.Subject;
import com.planificador.service.DataManager;
import com.planificador.service.PlanEstudio;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/** Alta, edición y borrado de una sesión del plan, como WeeklyPanel/TodayPanel de la PC. */
final class SesionDialogo {

    private SesionDialogo() { }

    /** `sesion` null = nueva en la fecha `fecha`. Cambiar la fecha de una sesión la mueve. */
    static void abrir(Context c, StudySession sesion, LocalDate fecha, Runnable despues) {
        List<Subject> materias = DataManager.getInstance().getSubjects();
        List<String> nombres = new ArrayList<>();
        for (Subject s : materias) nombres.add(s.getName());
        if (nombres.isEmpty()) nombres.add("General");
        int elegida = 0;
        for (int i = 0; i < materias.size(); i++) {
            if (sesion != null && materias.get(i).getId().equals(sesion.getSubjectId())) elegida = i;
        }

        Spinner materia = Vistas.selector(c, nombres, elegida);
        EditText fechaCampo = Vistas.campo(c, "AAAA-MM-DD", fecha.toString(), false);
        EditText hora = Vistas.campo(c, "HH:mm", sesion != null && sesion.getStartTime() != null ? sesion.getStartTime() : "", false);
        EditText tema = Vistas.campo(c, "Tema / actividad", sesion != null ? sesion.getTopicDescription() : "", false);
        EditText minutos = Vistas.campo(c, "Minutos", String.valueOf(sesion != null ? sesion.getDurationMinutes() : 60), true);
        EditText resultado = Vistas.campo(c, "Qué tenés que poder hacer al terminar",
                sesion != null && sesion.getExpectedResult() != null ? sesion.getExpectedResult() : "", false);
        LinearLayout f = Vistas.columna(c);
        f.addView(Vistas.etiquetado(c, "Fecha (AAAA-MM-DD)", fechaCampo));
        f.addView(Vistas.etiquetado(c, "Hora (HH:mm, opcional)", hora));
        f.addView(Vistas.etiquetado(c, "Materia", materia));
        f.addView(Vistas.etiquetado(c, "Tema / actividad", tema));
        f.addView(Vistas.etiquetado(c, "Duración (minutos)", minutos));
        f.addView(Vistas.etiquetado(c, "Resultado esperado (opcional)", resultado));

        Vistas.formulario(c, sesion == null ? "Agregar sesión" : "Editar sesión", f, () -> {
            LocalDate nuevaFecha;
            try {
                nuevaFecha = LocalDate.parse(fechaCampo.getText().toString().trim());
            } catch (DateTimeParseException e) {
                return "La fecha tiene que ser AAAA-MM-DD, por ejemplo " + LocalDate.now() + ".";
            }
            String h = hora.getText().toString().trim();
            if (!h.isEmpty() && !PlanEstudio.horaValida(h)) return "La hora tiene que ser HH:mm, por ejemplo 09:30.";
            String t = tema.getText().toString().trim();
            if (t.isEmpty()) return "El tema de estudio no puede estar vacío.";
            int min = Vistas.entero(minutos, 0);
            if (min < 1 || min > 1440) return "La duración tiene que ser un número de minutos entre 1 y 1440.";
            String res = resultado.getText().toString().trim();
            int i = materia.getSelectedItemPosition();
            String subjectId = materias.isEmpty() || i >= materias.size() ? "general" : materias.get(i).getId();
            DataManager dm = DataManager.getInstance();
            if (sesion == null) {
                dm.addStudySession(new StudySession("ss_" + java.util.UUID.randomUUID(), nuevaFecha.toString(),
                        h.isEmpty() ? null : h, subjectId, t, min, res.isEmpty() ? null : res, StudySession.ORIGEN_MANUAL));
            } else {
                // Se busca de nuevo: si mientras el diálogo estaba abierto se recargaron los datos, el objeto viejo
                // ya no es el que se guarda.
                StudySession actual = buscar(sesion.getId());
                if (actual == null) return "La sesión ya no existe: se borró en otro dispositivo.";
                actual.setSubjectId(subjectId);
                actual.setStartTime(h.isEmpty() ? null : h);
                actual.setTopicDescription(t);
                actual.setDurationMinutes(min);
                actual.setExpectedResult(res.isEmpty() ? null : res);
                if (nuevaFecha.equals(actual.fecha())) dm.saveData();
                else dm.moverSesion(actual, nuevaFecha);
            }
            despues.run();
            return null;
        });
    }

    /** La sesión de la guía con ese id en los datos actuales, o null. */
    static StudySession buscar(String id) {
        for (StudySession x : DataManager.getInstance().getStudySessions()) if (x.getId().equals(id)) return x;
        return null;
    }

    static void borrar(Context c, StudySession s, Runnable despues) {
        Vistas.confirmar(c, "¿Eliminar la sesión: " + s.getTopicDescription() + "?", () -> {
            DataManager.getInstance().removeStudySession(s.getId());
            despues.run();
        });
    }

    /** Tarjeta de una sesión: casilla de hecha, ▶ Cronómetro, Editar y Borrar. */
    static LinearLayout tarjeta(Context c, StudySession s, Runnable despues, Runnable cronometro) {
        Subject sub = DataManager.getInstance().getSubjectById(s.getSubjectId());
        String texto = (s.getStartTime() != null ? s.getStartTime() + " · " : "")
                + (sub != null ? sub.getName() : "General") + " — " + s.getTopicDescription()
                + " (" + s.getDurationMinutes() + " min)"
                + (s.getExpectedResult() != null && !s.getExpectedResult().isEmpty() ? "\nResultado: " + s.getExpectedResult() : "");
        return Vistas.tarjeta(c, s.isCompleted(),
                Vistas.casilla(c, texto, s.isCompleted(), m -> {
                    StudySession actual = buscar(s.getId());
                    if (actual != null) DataManager.getInstance().setSessionCompleted(actual, m);
                    despues.run();
                }),
                Vistas.fila(c,
                        Vistas.boton(c, "▶ Cronómetro", cronometro),
                        Vistas.boton(c, "Editar", () -> abrir(c, s, s.fecha() != null ? s.fecha() : LocalDate.now(), despues)),
                        Vistas.boton(c, "Borrar", () -> borrar(c, s, despues))));
    }
}
