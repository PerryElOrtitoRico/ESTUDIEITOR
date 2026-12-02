package com.planificador.ui;

import com.planificador.panel.PanelSincronizador.Resumen;
import panel.cliente.TextosConexion;
import panel.core.PanelClient.Conexion;

/** Textos de la ventana de conexión con el panel que dependen de datos; nunca incluyen el token. */
final class TextosPlanificador {

    private TextosPlanificador() {
    }

    static String prueba(Conexion resultado) {
        if (resultado == null) return "No responde";
        return switch (resultado) {
            case OK -> "Conectado";
            case NO_AUTORIZADO -> "Token inválido";
            case SIN_RESPUESTA -> "No responde";
        };
    }

    /** Aviso tras "Reenviar todo": distingue lo entregado de lo que quedó en cola. N = nuevos + cambiados. */
    static String reenvio(Resumen resumen, int pendientes) {
        if (!resumen.panelActivo()) return notaInactiva();
        int n = resumen.nuevos() + resumen.cambiados();
        return pendientes > 0
                ? "Se pusieron " + n + " registros en la cola; el panel no respondió, "
                  + "se mandarán cuando vuelva la conexión."
                : "Se mandaron " + n + " registros al panel.";
    }

    static String notaInactiva() {
        return "No hay una conexión activa guardada: no se envía nada al panel.";
    }

    static String errorAlGuardar(Throwable causa) {
        return "No se pudo guardar la configuración: " + TextosConexion.causa(causa);
    }

    static String errorAlReenviar(Throwable causa) {
        return "No se pudo reenviar: " + TextosConexion.causa(causa);
    }

    /** Tras guardar: si se esperaba enviar y la conexión guardada no quedó activa, la ventana sigue abierta. */
    static boolean debeCerrarTrasGuardar(boolean enviarMarcado, boolean activa) {
        return !enviarMarcado || activa;
    }

    static String borradosRetenidos(int n) {
        return "Hay " + n + " borrados retenidos por seguridad en el panel.";
    }

    /** Aviso tras "Confirmar borrados": distingue lo entregado de lo que quedó en cola. */
    static String borradosConfirmados(Resumen resumen, int pendientes) {
        if (!resumen.panelActivo()) return notaInactiva();
        return pendientes > 0
                ? "Se pusieron " + resumen.borrados() + " borrados en la cola; el panel no respondió, "
                  + "se mandarán cuando vuelva la conexión."
                : "Se borraron " + resumen.borrados() + " registros del panel.";
    }

    /** Contexto de la barra de herramientas: «6 de 10 h esta semana» (horas hechas de las planificadas). */
    static String horasSemana(int minutosHechos, int minutosPlanificados) {
        if (minutosPlanificados <= 0) return "Sin estudio planificado esta semana";
        return horas(minutosHechos) + " de " + horas(minutosPlanificados) + " h esta semana";
    }

    private static String horas(int minutos) {
        return minutos % 60 == 0 ? String.valueOf(minutos / 60)
                : String.format(java.util.Locale.ROOT, "%.1f", minutos / 60.0).replace('.', ',');
    }

    /** Píldora ámbar de la barra de herramientas; null si no hay nada que avisar. */
    static String aviso(int conflictos, int pendientesPanel) {
        String c = conflictos <= 0 ? null : conflictos == 1 ? "1 copia en conflicto" : conflictos + " copias en conflicto";
        String p = pendientesPanel <= 0 ? null
                : "Panel: " + pendientesPanel + (pendientesPanel == 1 ? " envío esperando" : " envíos esperando");
        if (c != null && p != null) return c + " · " + p;
        return c != null ? c : p;
    }
}
