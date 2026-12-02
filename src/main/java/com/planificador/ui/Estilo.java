package com.planificador.ui;

import com.formdev.flatlaf.ui.FlatLineBorder;
import com.francos.ui.MarcaEstado;
import com.francos.ui.Paleta;
import com.francos.ui.TemaFrancOS;

import javax.swing.AbstractButton;
import javax.swing.border.Border;
import java.awt.Color;
import java.awt.Insets;

/** Atajos del tema FrancOS que usan varias pantallas: tarjetas, casillas con estado por forma y colores en HTML. */
final class Estilo {
    private Estilo() { }

    /** Borde de tarjeta: línea de 1 px con esquinas de 10 px y margen interno. */
    static Border tarjeta(int vertical, int horizontal) {
        return new FlatLineBorder(new Insets(vertical, horizontal, vertical, horizontal),
                TemaFrancOS.color(Paleta.Neutro.LINEA), 1f, 10);
    }

    /** La casilla muestra ○ pendiente y ✓ hecho (forma, no solo color); sigue siendo una casilla para el teclado. */
    static <T extends AbstractButton> T casilla(T b) {
        b.setIcon(MarcaEstado.icono(MarcaEstado.Estado.PENDIENTE));
        b.setSelectedIcon(MarcaEstado.icono(MarcaEstado.Estado.HECHO));
        b.setIconTextGap(8);
        return b;
    }

    static Color secundario() { return TemaFrancOS.color(Paleta.Neutro.SECUNDARIO); }

    /** Gris secundario para {@code <font color=…>} dentro de etiquetas HTML. */
    static String gris() { return hex(secundario()); }

    /** Acento de la app «para texto», para HTML. */
    static String acento() { return hex(TemaFrancOS.acento().texto()); }

    /** Rojo de error/urgente, para HTML. */
    static String urgente() { return hex(TemaFrancOS.color(Paleta.Estado.ERROR)); }

    static String hex(Color c) { return String.format("#%06X", c.getRGB() & 0xFFFFFF); }
}
