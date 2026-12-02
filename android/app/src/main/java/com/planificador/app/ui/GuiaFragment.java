package com.planificador.app.ui;

import android.content.Context;
import android.view.Gravity;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.planificador.app.logica.DiasSemana;
import com.planificador.model.StudySession;
import com.planificador.service.DataManager;
import com.planificador.service.PlanEstudio;
import com.planificador.service.StudyTimeStats;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/** El plan de estudio por fecha, de a una semana o de a un mes. El plan se importa desde la PC y llega por Syncthing. */
public class GuiaFragment extends PantallaBase {

    private static final String[] MESES = {"Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio", "Julio", "Agosto",
            "Septiembre", "Octubre", "Noviembre", "Diciembre"};

    /** Día de referencia y vista elegida: se conservan al cambiar de pestaña mientras la app siga abierta. */
    private static LocalDate dia = LocalDate.now();
    private static boolean verMes;

    @Override
    void dibujar(LinearLayout raiz) {
        Context c = requireContext();
        titulo("Plan de estudio");
        raiz.addView(Vistas.fila(c,
                Vistas.boton(c, verMes ? "Ver semana" : "Ver mes", () -> {
                    verMes = !verMes;
                    refrescar();
                }),
                Vistas.boton(c, "◀", () -> mover(-1)),
                Vistas.boton(c, "Hoy", () -> {
                    dia = LocalDate.now();
                    refrescar();
                }),
                Vistas.boton(c, "▶", () -> mover(1))));
        if (verMes) mes(c, raiz);
        else semana(c, raiz);
    }

    private void mover(int paso) {
        dia = verMes ? dia.plusMonths(paso) : dia.plusWeeks(paso);
        refrescar();
    }

    private void semana(Context c, LinearLayout raiz) {
        LocalDate lunes = StudyTimeStats.weekStart(dia);
        raiz.addView(Vistas.subtitulo(c, "Semana del " + corta(lunes) + " al " + corta(lunes.plusDays(6))));
        for (int i = 0; i < 7; i++) dia(c, raiz, lunes.plusDays(i));
    }

    /** Encabezado de un día con su total y "+", y debajo sus sesiones. */
    private void dia(Context c, LinearLayout raiz, LocalDate fecha) {
        MainActivity a = (MainActivity) requireActivity();
        List<StudySession> sesiones = PlanEstudio.delDia(DataManager.getInstance().getStudySessions(), fecha);
        int total = PlanEstudio.minutos(sesiones);
        String nombre = DiasSemana.NOMBRES[fecha.getDayOfWeek().getValue() - 1] + " " + corta(fecha)
                + (fecha.equals(LocalDate.now()) ? " (hoy)" : "");
        raiz.addView(Vistas.fila(c,
                Vistas.subtitulo(c, nombre + (total > 0 ? " · " + StudyTimeStats.formatMinutes(total) : "")),
                Vistas.boton(c, "+", () -> SesionDialogo.abrir(c, null, fecha, this::refrescar))));
        for (StudySession s : sesiones) {
            raiz.addView(SesionDialogo.tarjeta(c, s, this::refrescar, () -> a.cronometroDe(s)));
        }
    }

    private void mes(Context c, LinearLayout raiz) {
        YearMonth mes = YearMonth.from(dia);
        raiz.addView(Vistas.subtitulo(c, MESES[mes.getMonthValue() - 1] + " " + mes.getYear()));
        List<StudySession> plan = DataManager.getInstance().getStudySessions();

        GridLayout grilla = new GridLayout(c);
        grilla.setColumnCount(7);
        for (String d : DiasSemana.NOMBRES) {
            TextView t = Vistas.texto(c, d.substring(0, 2));
            t.setGravity(Gravity.CENTER);
            grilla.addView(t, celda());
        }
        for (int i = 1; i < mes.atDay(1).getDayOfWeek().getValue(); i++) grilla.addView(new TextView(c), celda());
        for (int n = 1; n <= mes.lengthOfMonth(); n++) {
            LocalDate fecha = mes.atDay(n);
            List<StudySession> delDia = PlanEstudio.delDia(plan, fecha);
            boolean todasHechas = !delDia.isEmpty() && delDia.stream().allMatch(StudySession::isCompleted);
            // Botón de texto de Material 3 (48 dp de alto); el día elegido va delineado con el acento.
            com.google.android.material.button.MaterialButton b = new com.google.android.material.button.MaterialButton(
                    c, null, com.google.android.material.R.attr.borderlessButtonStyle);
            b.setPadding(0, 0, 0, 0);
            b.setInsetTop(0);
            b.setInsetBottom(0);
            b.setMinWidth(0);
            b.setMinimumWidth(0);
            b.setTextSize(12);
            // Día con todo hecho: ✓ (forma) además del verde.
            b.setText(n + (delDia.isEmpty() ? "" : "\n" + (todasHechas ? "✓ " : "") + PlanEstudio.minutos(delDia) + "'"));
            b.setTextColor(todasHechas ? Vistas.exito(c) : Vistas.color(c, com.planificador.app.R.color.texto));
            if (fecha.equals(dia)) {
                b.setTypeface(null, android.graphics.Typeface.BOLD);
                b.setStrokeWidth(Vistas.dp(c, 2));
                b.setStrokeColor(android.content.res.ColorStateList.valueOf(Vistas.color(c, com.planificador.app.R.color.acento)));
            }
            b.setContentDescription(DiasSemana.NOMBRES[fecha.getDayOfWeek().getValue() - 1] + " " + corta(fecha) + ": "
                    + delDia.size() + " sesiones, " + PlanEstudio.minutos(delDia) + " minutos" + (todasHechas ? ", todas hechas" : "")
                    + (fecha.equals(dia) ? ", elegido" : ""));
            b.setOnClickListener(v -> {
                dia = fecha;
                refrescar();
            });
            grilla.addView(b, celda());
        }
        raiz.addView(grilla);
        dia(c, raiz, dia);
    }

    /** Siete columnas del mismo ancho. */
    private static GridLayout.LayoutParams celda() {
        GridLayout.LayoutParams p = new GridLayout.LayoutParams(GridLayout.spec(GridLayout.UNDEFINED),
                GridLayout.spec(GridLayout.UNDEFINED, 1f));
        p.width = 0;
        return p;
    }

    private static String corta(LocalDate f) {
        return f.getDayOfMonth() + "/" + f.getMonthValue();
    }
}
