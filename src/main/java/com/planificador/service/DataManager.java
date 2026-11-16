package com.planificador.service;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.planificador.model.*;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class DataManager {
    private static final String FILE_NAME = "planificador_datos.json";
    private static final String APP_DIR = "planificador-estudio";
    private static DataManager instance;

    private final Path dataFile;                     // JSON viejo (origen de la migración) y ancla local de los archivos del Panel
    private final CarpetaDatos carpeta;              // carpeta sincronizada por Syncthing: un archivo por entidad
    private String avisoMigracion;                   // no null si el JSON viejo estaba dañado o no se pudo migrar
    private String avisoCarpeta;                     // no null si hay archivos ilegibles en la carpeta
    private int conflictos;                          // copias *.sync-conflict-* de la última lectura
    private boolean guardadoPendiente;               // el último guardado falló: lo que está en memoria todavía no llegó al disco
    private List<Subject> subjects = new ArrayList<>();
    private List<StudySession> studySessions = new ArrayList<>();
    private List<ImportantDate> importantDates = new ArrayList<>();
    private List<StudyLog> studyLogs = new ArrayList<>();
    private PomodoroSettings pomodoroSettings = new PomodoroSettings();
    private String loadWarning;                      // lo pone loadData() si el JSON viejo no se pudo leer
    private java.util.function.Consumer<String> saveErrorListener;
    private volatile Runnable alGuardar;             // se llama tras cada guardado exitoso; null = ninguno

    /**
     * @param dataFile    archivo donde se guardan y leen los datos
     * @param legacyFiles ubicaciones viejas: si dataFile no existe, se copia la modificada más recientemente
     */
    DataManager(Path dataFile, List<Path> legacyFiles) {
        this(dataFile, dataFile.getParent().resolve("sync"), legacyFiles);
    }

    /**
     * @param dataFile    JSON viejo: se migra una sola vez a la carpeta; junto a él quedan los archivos del Panel
     * @param carpeta     carpeta sincronizada (un archivo por entidad)
     * @param legacyFiles ubicaciones aún más viejas del JSON
     */
    DataManager(Path dataFile, Path carpeta, List<Path> legacyFiles) {
        this.dataFile = dataFile;
        this.carpeta = new CarpetaDatos(carpeta);
        migrateLegacyFile(legacyFiles);
        // Si la migración falló a medias, se deshizo y quedan en memoria los datos del JSON: el próximo guardado
        // los escribe todos en la carpeta (que está vacía), y si no hay guardado se reintenta al abrir otra vez.
        if (migrarACarpeta()) cargarCarpeta(true);
        else guardadoPendiente = true;   // los datos del JSON están solo en memoria hasta el próximo guardado
    }

    public static synchronized DataManager getInstance() {
        if (instance == null) {
            Path home = Path.of(System.getProperty("user.home"));
            // Antes los datos se guardaban en la carpeta desde donde se abría la app.
            List<Path> legacy = List.of(
                    Path.of(System.getProperty("user.dir")).resolve(FILE_NAME),
                    home.resolve(FILE_NAME));
            instance = new DataManager(resolveDataFile(System.getenv(), home), resolveDataFolder(home), legacy);
        }
        return instance;
    }

    /** Android: el singleton usa esta carpeta sincronizada y este archivo local (que no existe: no migra nada). */
    public static synchronized void iniciar(Path dataFile, Path carpeta) {
        instance = new DataManager(dataFile, carpeta, List.of());
    }

    /** Solo para tests: el singleton pasa a usar este archivo (así ningún test toca los datos reales). */
    public static synchronized void initForTests(Path dataFile) {
        instance = new DataManager(dataFile, List.of());
    }

    /** Ubicación fija según el estándar XDG: $XDG_DATA_HOME o ~/.local/share. */
    static Path resolveDataFile(Map<String, String> env, Path home) {
        String xdg = env.get("XDG_DATA_HOME");
        Path base = (xdg != null && !xdg.isBlank()) ? Path.of(xdg) : home.resolve(".local/share");
        return base.resolve(APP_DIR).resolve(FILE_NAME);
    }

    /** Carpeta sincronizada: ~/Documentos/Carpeta personal/Estudieitor/Datos. */
    static Path resolveDataFolder(Path home) {
        return home.resolve("Documentos").resolve("Carpeta personal").resolve("Estudieitor").resolve("Datos");
    }

    public Path getDataFile() { return dataFile; }

    public Path getDataFolder() { return carpeta.raiz(); }

    /** Copias de conflicto de Syncthing en la última lectura de la carpeta. */
    public int getConflictCount() { return conflictos; }

    /** Aviso para mostrar al usuario si hay datos que no se pudieron leer; null si todo se leyó bien. */
    public String getLoadWarning() {
        if (avisoMigracion == null) return avisoCarpeta;
        if (avisoCarpeta == null) return avisoMigracion;
        return avisoMigracion + "\n\n" + avisoCarpeta;
    }

    /** Los datos en memoria, para CarpetaDatos. */
    CarpetaDatos.Datos datos() {
        return new CarpetaDatos.Datos(subjects, studySessions, importantDates, studyLogs, pomodoroSettings);
    }

    /**
     * Pasa el JSON viejo a la carpeta, una sola vez: solo si no existe la marca "migrado-a-carpeta" junto a
     * dataFile, la carpeta está vacía y el JSON existe y se lee bien. El JSON no se borra.
     * @return false si falló a medias (se deshizo lo escrito y los datos del JSON quedan en memoria)
     */
    boolean migrarACarpeta() {
        Path marca = dataFile.resolveSibling("migrado-a-carpeta");
        try {
            if (Files.exists(marca) || !carpeta.vacia() || !Files.exists(dataFile)) return true;
            loadData();
            if (loadWarning != null) {
                avisoMigracion = loadWarning;
                return true;
            }
            carpeta.escribir(datos());
            Files.write(marca, LocalDate.now().toString().getBytes(StandardCharsets.UTF_8));
            System.err.println("Datos migrados de " + dataFile + " a " + carpeta.raiz());
            return true;
        } catch (IOException e) {
            e.printStackTrace();
            try {
                carpeta.deshacerLoEscrito(); // la carpeta vuelve a quedar vacía: se reintenta en el próximo arranque
            } catch (IOException ex) {
                ex.printStackTrace();
            }
            avisoMigracion = "No se pudieron pasar los datos de " + dataFile + " a " + carpeta.raiz() + ":\n" + e.getMessage()
                    + "\nSe vuelve a intentar al guardar o la próxima vez que abras el programa.";
            return false;
        }
    }

    /** Lee la carpeta y reemplaza los datos en memoria. Devuelve si cambió algo desde la lectura o escritura anterior. */
    private boolean cargarCarpeta(boolean siempre) {
        try {
            CarpetaDatos.Lectura l = carpeta.leer();
            conflictos = l.conflictos();
            avisoCarpeta = l.ilegibles().isEmpty() ? null
                    : "Estos archivos de " + carpeta.raiz() + " no se pudieron leer y no se van a tocar:\n"
                      + String.join("\n", l.ilegibles());
            // Sin cambios en disco se conservan los objetos en memoria: las pantallas los tienen agarrados y
            // editarlos tiene que seguir guardando.
            if (!siempre && !l.cambio()) return false;
            subjects = l.datos().subjects();
            studySessions = l.datos().studySessions();
            importantDates = l.datos().importantDates();
            studyLogs = l.datos().studyLogs();
            pomodoroSettings = l.datos().pomodoroSettings();
            return l.cambio();
        } catch (IOException e) {
            e.printStackTrace();
            avisoCarpeta = "No se pudo leer la carpeta de datos " + carpeta.raiz() + ":\n" + e.getMessage();
            return false;
        }
    }

    /** Relee la carpeta (lo que trajo Syncthing). Si cambió algo, avisa al oyente alGuardar y devuelve true. */
    public boolean recargar() {
        // Si el último guardado falló, primero se reintenta (sin diálogo): recargar antes perdería lo no guardado.
        if (guardadoPendiente && !guardar(false)) return false;
        boolean cambio = cargarCarpeta(false);
        if (cambio) notificar();
        return cambio;
    }

    /** Llama al oyente alGuardar; si falla, no rompe nada. */
    private void notificar() {
        Runnable oyente = alGuardar;
        if (oyente != null) {
            try {
                oyente.run();
            } catch (RuntimeException e) {
                // un oyente que falla nunca rompe el guardado
            }
        }
    }

    /** Quién se entera cuando no se puede guardar (la interfaz muestra un diálogo). */
    public void setSaveErrorListener(java.util.function.Consumer<String> listener) { this.saveErrorListener = listener; }

    /** Un único oyente que se avisa después de cada guardado exitoso (nunca si falló). null lo quita. */
    public void setAlGuardar(Runnable oyente) { this.alGuardar = oyente; }

    private void migrateLegacyFile(List<Path> legacyFiles) {
        if (Files.exists(dataFile)) {
            return;
        }
        // Puede haber varias copias viejas (p. ej. una plantilla vacía en la carpeta del proyecto):
        // la más reciente es la que tiene los datos en uso.
        Path newest = null;
        for (Path legacy : legacyFiles) {
            if (Files.isRegularFile(legacy) && (newest == null || lastModified(legacy) > lastModified(newest))) {
                newest = legacy;
            }
        }
        if (newest == null) {
            return;
        }
        try {
            Files.createDirectories(dataFile.getParent());
            // Se copia (no se mueve): el archivo viejo queda como respaldo.
            Files.copy(newest, dataFile);
            System.err.println("Datos migrados de " + newest + " a " + dataFile);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static long lastModified(Path file) {
        try {
            return Files.getLastModifiedTime(file).toMillis();
        } catch (IOException e) {
            return Long.MIN_VALUE;
        }
    }

    public List<Subject> getSubjects() { return subjects; }
    public List<StudySession> getStudySessions() { return studySessions; }
    public List<ImportantDate> getImportantDates() { return importantDates; }

    /** Sesiones de estudio hechas (Pomodoro). Nunca null. */
    public List<StudyLog> getStudyLogs() {
        return studyLogs;
    }

    /**
     * Agrega la sesión y guarda. La misma sesión puede llegar dos veces (en Android, la alarma y la app recuperan el
     * mismo reloj a la vez): un id repetido no se agrega de nuevo.
     * @return true si la sesión quedó escrita en disco; false si el guardado falló (queda en memoria, pendiente)
     */
    public boolean addStudyLog(StudyLog log) {
        boolean existe = studyLogs.stream().anyMatch(l -> l.getId().equals(log.getId()));
        if (!existe) studyLogs.add(log);
        else if (!guardadoPendiente) return true;
        saveData();
        return !guardadoPendiente;
    }

    /** Texto de una nota: recortado; vacío o null → null. */
    public static String limpiarNota(String texto) {
        if (texto == null) return null;
        String t = texto.strip();
        return t.isEmpty() ? null : t;
    }

    /** Cambia la nota de la sesión con ese id (limpiada con limpiarNota) y guarda. Si no existe, no hace nada. */
    public void setStudyLogNote(String logId, String note) {
        for (StudyLog l : studyLogs) {
            if (l.getId().equals(logId)) {
                l.setNote(limpiarNota(note));
                saveData();
                return;
            }
        }
    }

    /** Ajustes del Pomodoro. Nunca null. */
    public PomodoroSettings getPomodoroSettings() {
        return pomodoroSettings;
    }

    public void setPomodoroSettings(PomodoroSettings settings) {
        this.pomodoroSettings = settings;
        saveData();
    }

    public Subject getSubjectById(String id) {
        return subjects.stream().filter(s -> s.getId().equals(id)).findFirst().orElse(null);
    }

    public void addSubject(Subject subject) {
        subjects.add(subject);
        saveData();
    }

    public void removeSubject(String subjectId) {
        subjects.removeIf(s -> s.getId().equals(subjectId));
        studySessions.removeIf(sess -> subjectId.equals(sess.getSubjectId()));
        importantDates.removeIf(d -> subjectId.equals(d.getSubjectId()));
        saveData();
    }

    /**
     * Marca o desmarca una sesión del plan. Al marcarla queda en el historial con la fecha de la sesión planeada;
     * al desmarcarla, se quita esa entrada (nunca la cronometrada).
     */
    public void setSessionCompleted(StudySession session, boolean done) {
        session.setCompleted(done);
        String logId = "guia_" + session.getId() + "_" + session.getDate();
        studyLogs.removeIf(l -> logId.equals(l.getId()));
        // Si ya se cronometró esta sesión, esos minutos ya están en el historial: no se duplican.
        if (done && !ImportadorPlan.cronometrada(session, studyLogs)) {
            StudyLog log = new StudyLog(logId, session.getSubjectId(), null, session.getTopicDescription(),
                    session.getDate(), session.getStartTime(), session.getDurationMinutes());
            log.setSource("guia");
            studyLogs.add(log);
        }
        saveData();
    }

    /** Cambia la fecha de una sesión del plan; si estaba hecha, su entrada del historial pasa a la fecha nueva. */
    public void moverSesion(StudySession session, LocalDate nuevaFecha) {
        boolean hecha = session.isCompleted();
        if (hecha) studyLogs.removeIf(l -> ("guia_" + session.getId() + "_" + session.getDate()).equals(l.getId()));
        session.setDate(nuevaFecha.toString());
        if (hecha) setSessionCompleted(session, true);
        else saveData();
    }

    /** Aplica una importación del .ics de una sola vez (un solo guardado). */
    public void aplicarImportacion(ImportadorPlan.Cambios c) {
        subjects.addAll(c.materiasNuevas());
        studySessions.removeIf(s -> c.quitar().contains(s.getId()));
        studySessions.addAll(c.agregar());
        importantDates.addAll(c.fechasNuevas());
        saveData();
    }

    public void addStudySession(StudySession session) {
        studySessions.add(session);
        saveData();
    }

    public void removeStudySession(String sessionId) {
        studySessions.removeIf(s -> s.getId().equals(sessionId));
        saveData();
    }

    public void addImportantDate(ImportantDate date) {
        importantDates.add(date);
        saveData();
    }

    public void removeImportantDate(String dateId) {
        importantDates.removeIf(d -> d.getId().equals(dateId));
        saveData();
    }

    /** Escribe en la carpeta solo lo que cambió; lo que cambió en otro dispositivo no se pisa y se recarga. */
    public void saveData() {
        guardar(true);
    }

    /** @param avisar si avisa los errores por saveErrorListener. @return false si no se pudo escribir. */
    private boolean guardar(boolean avisar) {
        try {
            CarpetaDatos.Escritura e = carpeta.escribir(datos());
            guardadoPendiente = false;
            if (!e.noPisados().isEmpty()) {
                cargarCarpeta(true);
                if (saveErrorListener != null) {
                    saveErrorListener.accept("Algunos datos cambiaron en otro dispositivo mientras la app estaba abierta y no se pisaron ("
                            + e.noPisados().size() + "). Se cargó la versión más nueva; repetí el cambio si hacía falta.");
                }
            }
        } catch (IOException | RuntimeException e) {
            // RuntimeException: un dato inesperado no debe frenar los guardados en silencio
            e.printStackTrace();
            guardadoPendiente = true;
            if (avisar && saveErrorListener != null) {
                saveErrorListener.accept("No se pudieron guardar los datos en " + carpeta.raiz() + ":\n" + e.getMessage()
                        + "\nSe vuelve a intentar al guardar de nuevo o al volver a la ventana.");
            }
            return false;
        }
        notificar();
        return true;
    }

    public void loadData() {
        if (!Files.exists(dataFile)) {
            clearAll(); // primera vez: arranca vacío
            return;
        }

        try (Reader reader = Files.newBufferedReader(dataFile, StandardCharsets.UTF_8)) {
            Gson gson = new Gson();
            AppData data = gson.fromJson(reader, AppData.class);
            if (data != null) {
                applyLoaded(data);
            } else {
                clearAll();
            }
        } catch (Exception e) {
            e.printStackTrace();
            Path backup = backupDamagedFile();
            clearAll();
            loadWarning = "No se pudo leer el archivo de datos (" + dataFile + ").\n"
                    + (backup != null ? "Se guardó una copia en:\n" + backup + "\n" : "No se pudo guardar una copia.\n")
                    + "El programa arranca vacío; lo que cargues se guarda en la carpeta de datos y el archivo dañado queda como respaldo.";
        }
    }

    private void clearAll() {
        subjects = new ArrayList<>();
        studySessions = new ArrayList<>();
        importantDates = new ArrayList<>();
        studyLogs = new ArrayList<>();
        pomodoroSettings = new PomodoroSettings();
    }

    /** Copia a los campos lo leído del JSON. Un campo que falta (JSON viejo) queda vacío o con su valor por defecto. */
    private void applyLoaded(AppData data) {
        this.subjects = data.subjects != null ? data.subjects : new ArrayList<>();
        this.studySessions = new ArrayList<>(); // la grilla semanal vieja no se migra: el plan por fecha empieza de cero
        this.importantDates = data.importantDates != null ? data.importantDates : new ArrayList<>();
        this.studyLogs = data.studyLogs != null ? data.studyLogs : new ArrayList<>();
        this.pomodoroSettings = data.pomodoroSettings != null ? data.pomodoroSettings : new PomodoroSettings();
    }

    /** Guarda una copia del archivo ilegible antes de que el próximo guardado lo pise. */
    private Path backupDamagedFile() {
        String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
        Path backup = dataFile.resolveSibling(FILE_NAME + ".danado-" + stamp);
        try {
            Files.copy(dataFile, backup, StandardCopyOption.REPLACE_EXISTING);
            System.err.println("El archivo de datos no se pudo leer; copia guardada en " + backup);
            return backup;
        } catch (IOException e) {
            e.printStackTrace();
            return null;
        }
    }

    private static class AppData {
        List<Subject> subjects;
        List<StudySession> studySessions;
        List<ImportantDate> importantDates;
        List<StudyLog> studyLogs;               // nuevo: puede faltar en un JSON viejo
        PomodoroSettings pomodoroSettings;      // nuevo: puede faltar en un JSON viejo

        AppData(List<Subject> subjects, List<StudySession> studySessions, List<ImportantDate> importantDates,
                List<StudyLog> studyLogs, PomodoroSettings pomodoroSettings) {
            this.subjects = subjects;
            this.studySessions = studySessions;
            this.importantDates = importantDates;
            this.studyLogs = studyLogs;
            this.pomodoroSettings = pomodoroSettings;
        }
    }
}