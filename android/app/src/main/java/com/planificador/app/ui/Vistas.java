package com.planificador.app.ui;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.util.TypedValue;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.planificador.app.R;

import java.util.List;
import java.util.function.Consumer;

/** Piezas de interfaz armadas por código, para no repetir un layout XML por pantalla. */
final class Vistas {

    private Vistas() { }

    /** Colores de FrancOS (values/colors.xml y values-night/colors.xml): siguen al modo claro u oscuro. */
    static int color(Context c, int id) {
        return c.getColor(id);
    }

    static int exito(Context c) { return color(c, R.color.exito); }

    static int error(Context c) { return color(c, R.color.error); }

    /** Estilo de texto del tema (p. ej. textAppearanceTitleMedium). */
    private static void estilo(TextView t, int attr) {
        TypedValue v = new TypedValue();
        t.getContext().getTheme().resolveAttribute(attr, v, true);
        t.setTextAppearance(v.resourceId);
    }

    static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static LinearLayout columna(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout fila(Context c, View... vistas) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(android.view.Gravity.CENTER_VERTICAL);
        for (View v : vistas) l.addView(v);
        return l;
    }

    static TextView texto(Context c, String s) {
        TextView t = new TextView(c);
        t.setText(s);
        estilo(t, com.google.android.material.R.attr.textAppearanceBodyLarge);
        t.setPadding(0, dp(c, 4), 0, dp(c, 4));
        return t;
    }

    static TextView subtitulo(Context c, String s) {
        TextView t = texto(c, s);
        estilo(t, com.google.android.material.R.attr.textAppearanceTitleMedium);
        t.setPadding(0, dp(c, 12), 0, dp(c, 4));
        return t;
    }

    /** Botón secundario (delineado de Material 3). */
    static Button boton(Context c, String s, Runnable accion) {
        return boton(c, s, accion, com.google.android.material.R.attr.materialButtonOutlinedStyle);
    }

    /** Botón de la acción principal de la pantalla (relleno con el acento). */
    static Button botonPrincipal(Context c, String s, Runnable accion) {
        return boton(c, s, accion, com.google.android.material.R.attr.materialButtonStyle);
    }

    private static Button boton(Context c, String s, Runnable accion, int estilo) {
        MaterialButton b = new MaterialButton(c, null, estilo);
        b.setText(s);
        // Al ancho del texto: en una columna, sin esto se estira a todo el ancho (feo en la tablet).
        b.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        b.setOnClickListener(v -> accion.run());
        return b;
    }

    /** Fila de una lista de navegación (pantalla Más): 56 dp, toda tocable, con la flecha a la derecha. */
    static TextView filaMenu(Context c, String s, Runnable accion) {
        TextView t = texto(c, s);
        t.setMinHeight(dp(c, 56));
        t.setGravity(android.view.Gravity.CENTER_VERTICAL);
        t.setPadding(dp(c, 8), 0, dp(c, 8), 0);
        TypedValue v = new TypedValue();
        c.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, v, true);
        t.setBackgroundResource(v.resourceId);
        android.graphics.drawable.Drawable flecha = c.getDrawable(R.drawable.ic_siguiente);
        t.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, flecha, null);
        t.setOnClickListener(x -> accion.run());
        return t;
    }

    static CheckBox casilla(Context c, String s, boolean marcada, Consumer<Boolean> alCambiar) {
        CheckBox cb = new MaterialCheckBox(c);
        cb.setText(s);
        cb.setChecked(marcada);
        cb.setOnCheckedChangeListener((v, m) -> alCambiar.accept(m));
        return cb;
    }

    /**
     * Tarjeta delineada de Material 3 (borde LINEA, esquinas de 12 dp). `destacado` (sesión hecha) la bordea de verde;
     * el estado lo dice también la casilla tildada, no solo el color.
     */
    static LinearLayout tarjeta(Context c, boolean destacado, View... vistas) {
        LinearLayout l = columna(c);
        int p = dp(c, 12);
        l.setPadding(p, p, p, p);
        GradientDrawable fondo = new GradientDrawable();
        fondo.setCornerRadius(dp(c, 12));
        fondo.setColor(color(c, R.color.contenido));
        fondo.setStroke(dp(c, destacado ? 2 : 1), destacado ? exito(c) : color(c, R.color.linea));
        l.setBackground(fondo);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(c, 6), 0, dp(c, 6));
        l.setLayoutParams(lp);
        for (View v : vistas) l.addView(v);
        return l;
    }

    static Spinner selector(Context c, List<String> opciones, int elegido) {
        Spinner s = new Spinner(c);
        s.setAdapter(new ArrayAdapter<>(c, android.R.layout.simple_spinner_dropdown_item, opciones));
        if (elegido >= 0 && elegido < opciones.size()) s.setSelection(elegido);
        return s;
    }

    static EditText campo(Context c, String pista, String valor, boolean numerico) {
        EditText e = new EditText(c);
        e.setHint(pista);
        e.setText(valor);
        e.setInputType(numerico ? InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
                : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        return e;
    }

    static EditText campoMultilinea(Context c, String pista) {
        EditText e = campo(c, pista, "", false);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        e.setMinLines(4);
        return e;
    }

    /** Etiqueta arriba y la vista debajo (para los formularios). */
    static LinearLayout etiquetado(Context c, String etiqueta, View v) {
        LinearLayout l = columna(c);
        l.addView(texto(c, etiqueta));
        l.addView(v);
        return l;
    }

    /**
     * Diálogo con un formulario. `alGuardar` devuelve un texto de error (el diálogo queda abierto para corregir)
     * o null si se guardó.
     */
    static void formulario(Context c, String titulo, View contenido, java.util.function.Supplier<String> alGuardar) {
        android.widget.ScrollView sv = new android.widget.ScrollView(c);
        int p = dp(c, 16);
        contenido.setPadding(p, p / 2, p, 0);
        sv.addView(contenido);
        AlertDialog d = new MaterialAlertDialogBuilder(c).setTitle(titulo).setView(sv)
                .setPositiveButton("Guardar", null).setNegativeButton("Cancelar", null).create();
        d.setOnShowListener(x -> d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String error = alGuardar.get();
            if (error == null) d.dismiss();
            else aviso(c, error);
        }));
        d.show();
    }

    static void confirmar(Context c, String mensaje, Runnable si) {
        new MaterialAlertDialogBuilder(c).setMessage(mensaje)
                .setPositiveButton("Sí", (d, w) -> si.run()).setNegativeButton("No", null).show();
    }

    static void aviso(Context c, String mensaje) {
        new MaterialAlertDialogBuilder(c).setTitle("Atención").setMessage(mensaje).setPositiveButton("OK", null).show();
    }

    /** Entero del campo, o `porDefecto` si no es un número (como la PC). */
    static int entero(EditText e, int porDefecto) {
        try {
            return Integer.parseInt(e.getText().toString().trim());
        } catch (NumberFormatException ex) {
            return porDefecto;
        }
    }
}
