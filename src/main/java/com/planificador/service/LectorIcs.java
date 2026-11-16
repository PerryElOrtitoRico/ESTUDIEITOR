package com.planificador.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/** Lee los eventos (VEVENT) de un archivo .ics: título, descripción, inicio y fin en hora local. */
public final class LectorIcs {
    private LectorIcs() { }

    /** inicio y fin en la hora local de {@code zona}; fin puede ser null. */
    public record Evento(String titulo, String descripcion, LocalDateTime inicio, LocalDateTime fin) { }

    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss");
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("yyyyMMdd");

    /** Los eventos con título e inicio legibles, en el orden del archivo. Lo que no se entiende se saltea. */
    public static List<Evento> leer(String texto, ZoneId zona) {
        List<Evento> eventos = new ArrayList<>();
        String titulo = null, descripcion = null;
        LocalDateTime inicio = null, fin = null;
        int profundidad = 0;   // 1 = dentro de VEVENT; más = dentro de un VALARM u otro componente anidado
        for (String linea : desplegar(texto)) {
            if (linea.startsWith("BEGIN:")) {
                if (profundidad > 0 || linea.equals("BEGIN:VEVENT")) profundidad++;
                if (profundidad == 1) {
                    titulo = descripcion = null;
                    inicio = fin = null;
                }
                continue;
            }
            if (linea.startsWith("END:")) {
                if (profundidad == 1 && titulo != null && inicio != null) {
                    eventos.add(new Evento(titulo, descripcion == null ? "" : descripcion, inicio, fin));
                }
                if (profundidad > 0) profundidad--;
                continue;
            }
            if (profundidad != 1) continue;
            int dosPuntos = linea.indexOf(':');
            if (dosPuntos < 0) continue;
            String clave = linea.substring(0, dosPuntos);
            String valor = linea.substring(dosPuntos + 1);
            String nombre = clave.contains(";") ? clave.substring(0, clave.indexOf(';')) : clave;
            switch (nombre) {
                case "SUMMARY" -> titulo = desescapar(valor).strip();
                case "DESCRIPTION" -> descripcion = desescapar(valor);
                case "DTSTART" -> inicio = momento(valor, zona);
                case "DTEND" -> fin = momento(valor, zona);
                default -> { }
            }
        }
        return eventos;
    }

    /** Une las líneas plegadas (las que siguen empiezan con espacio o tabulación). */
    static List<String> desplegar(String texto) {
        List<String> out = new ArrayList<>();
        for (String l : texto.split("\r?\n")) {
            if ((l.startsWith(" ") || l.startsWith("\t")) && !out.isEmpty()) {
                out.set(out.size() - 1, out.get(out.size() - 1) + l.substring(1));
            } else {
                out.add(l);
            }
        }
        return out;
    }

    /** {@code \n} es salto de línea; {@code \,} {@code \;} y {@code \\} son el carácter literal. */
    static String desescapar(String v) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < v.length(); i++) {
            char c = v.charAt(i);
            if (c == '\\' && i + 1 < v.length()) {
                char s = v.charAt(++i);
                sb.append(s == 'n' || s == 'N' ? '\n' : s);
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    /** "20261109T120000Z" (UTC, se pasa a la zona), "20261109T120000" (ya local) o "20261109" (día entero). */
    static LocalDateTime momento(String valor, ZoneId zona) {
        String v = valor.strip();
        try {
            if (v.endsWith("Z")) {
                return LocalDateTime.parse(v.substring(0, v.length() - 1), FECHA_HORA)
                        .atOffset(ZoneOffset.UTC).atZoneSameInstant(zona).toLocalDateTime();
            }
            if (v.contains("T")) return LocalDateTime.parse(v, FECHA_HORA);
            return LocalDate.parse(v, FECHA).atStartOfDay();
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
