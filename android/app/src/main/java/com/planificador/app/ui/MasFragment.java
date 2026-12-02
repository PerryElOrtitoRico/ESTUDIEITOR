package com.planificador.app.ui;

import android.content.Context;
import android.widget.LinearLayout;

/** Lista de las demás pantallas; cada una se abre encima, con la flecha atrás para volver. */
public class MasFragment extends PantallaBase {

    @Override
    void dibujar(LinearLayout raiz) {
        Context c = requireContext();
        MainActivity a = (MainActivity) requireActivity();
        titulo("Más");
        raiz.addView(Vistas.filaMenu(c, "Materias", () -> a.abrir(new MateriasFragment())));
        raiz.addView(Vistas.filaMenu(c, "Fechas clave", () -> a.abrir(new FechasFragment())));
        raiz.addView(Vistas.filaMenu(c, "Progreso", () -> a.abrir(new ProgresoFragment())));
        raiz.addView(Vistas.filaMenu(c, "Tiempo", () -> a.abrir(new TiempoFragment())));
        raiz.addView(Vistas.filaMenu(c, "Cursada", () -> a.abrir(new CursadaFragment())));
        raiz.addView(Vistas.filaMenu(c, "Ajustes del Pomodoro", () -> a.abrir(new AjustesFragment())));
    }
}
