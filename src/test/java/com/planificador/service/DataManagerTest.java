package com.planificador.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;
import java.util.Map;

import com.planificador.model.CourseRules;
import com.planificador.model.Evaluation;
import com.planificador.model.PomodoroSettings;
import com.planificador.model.StudyLog;
import com.planificador.model.StudySession;
import com.planificador.model.Subject;

import static org.junit.jupiter.api.Assertions.*;

class DataManagerTest {

    private static final String DATOS_EJEMPLO = """
            {
              "subjects": [
                { "id": "m1", "name": "Mecánica de Fluidos", "color": "#000000",
                  "professor": "Prof", "schedule": "Lun", "units": [] }
              ],
              "studySessions": [],
              "importantDates": []
            }
            """;

    @TempDir
    Path tmp;

    @Test
    void usaXdgDataHomeCuandoEstaDefinido() {
        Path archivo = DataManager.resolveDataFile(Map.of("XDG_DATA_HOME", "/datos/xdg"), Path.of("/home/u"));
        assertEquals(Path.of("/datos/xdg/planificador-estudio/planificador_datos.json"), archivo);
    }

    @Test
    void usaLocalShareDelHomeSiNoHayXdg() {
        Path archivo = DataManager.resolveDataFile(Map.of(), Path.of("/home/u"));
        assertEquals(Path.of("/home/u/.local/share/planificador-estudio/planificador_datos.json"), archivo);
    }

    @Test
    void ignoraXdgDataHomeVacio() {
        Path archivo = DataManager.resolveDataFile(Map.of("XDG_DATA_HOME", " "), Path.of("/home/u"));
        assertEquals(Path.of("/home/u/.local/share/planificador-estudio/planificador_datos.json"), archivo);
    }

    @Test
    void migraElArchivoViejoSinBorrarlo() throws IOException {
        Path viejo = tmp.resolve("home/planificador_datos.json");
        Files.createDirectories(viejo.getParent());
        Files.writeString(viejo, DATOS_EJEMPLO, StandardCharsets.UTF_8);
        Path nuevo = tmp.resolve("share/planificador-estudio/planificador_datos.json");

        DataManager dm = new DataManager(nuevo, List.of(viejo));

        assertEquals("Mecánica de Fluidos", dm.getSubjects().get(0).getName());
        assertTrue(Files.exists(nuevo), "debe crear el archivo en la ubicación fija");
        assertEquals(DATOS_EJEMPLO, Files.readString(viejo, StandardCharsets.UTF_8), "el archivo viejo queda intacto");
    }

    @Test
    void entreVariosArchivosViejosMigraElMasReciente() throws IOException {
        Path plantillaVacia = tmp.resolve("proyecto/planificador_datos.json");
        Files.createDirectories(plantillaVacia.getParent());
        Files.writeString(plantillaVacia, "{\"subjects\": [], \"studySessions\": [], \"importantDates\": []}",
                StandardCharsets.UTF_8);
        Files.setLastModifiedTime(plantillaVacia, FileTime.fromMillis(1_000_000L));
        Path datosReales = tmp.resolve("home/planificador_datos.json");
        Files.createDirectories(datosReales.getParent());
        Files.writeString(datosReales, DATOS_EJEMPLO, StandardCharsets.UTF_8);
        Files.setLastModifiedTime(datosReales, FileTime.fromMillis(2_000_000L));
        Path nuevo = tmp.resolve("share/planificador_datos.json");

        DataManager dm = new DataManager(nuevo, List.of(plantillaVacia, datosReales));

        assertEquals("Mecánica de Fluidos", dm.getSubjects().get(0).getName());
    }

    @Test
    void prefiereElArchivoNuevoSiYaExiste() throws IOException {
        Path viejo = tmp.resolve("viejo.json");
        Files.writeString(viejo, DATOS_EJEMPLO.replace("Mecánica de Fluidos", "Vieja"), StandardCharsets.UTF_8);
        Path nuevo = tmp.resolve("nuevo/planificador_datos.json");
        Files.createDirectories(nuevo.getParent());
        Files.writeString(nuevo, DATOS_EJEMPLO, StandardCharsets.UTF_8);

        DataManager dm = new DataManager(nuevo, List.of(viejo));

        assertEquals("Mecánica de Fluidos", dm.getSubjects().get(0).getName());
    }

    @Test
    void sinArchivosArrancaVacio() {
        Path nuevo = tmp.resolve("a/b/planificador_datos.json");

        DataManager dm = new DataManager(nuevo, List.of(tmp.resolve("no-existe.json")));

        assertTrue(dm.getSubjects().isEmpty());
        assertTrue(dm.getStudySessions().isEmpty());
        assertNull(dm.getLoadWarning());
    }

    @Test
    void guardaYVuelveACargarDesdeLaCarpeta() {
        Path nuevo = tmp.resolve("datos/planificador_datos.json");
        DataManager dm = new DataManager(nuevo, List.of());
        dm.addSubject(new Subject("s1", "Física", "#000000", "", ""));
        dm.addSubject(new Subject("s2", "Química", "#000000", "", ""));
        dm.removeSubject("s1");

        DataManager recargado = new DataManager(nuevo, List.of());

        assertEquals(1, recargado.getSubjects().size());
        assertEquals("Química", recargado.getSubjects().get(0).getName());
    }

    @Test
    void unArchivoDanadoSeRespaldaAntesDeReemplazarlo() throws IOException {
        Path nuevo = tmp.resolve("datos/planificador_datos.json");
        Files.createDirectories(nuevo.getParent());
        Files.writeString(nuevo, "{ esto no es json válido", StandardCharsets.UTF_8);

        DataManager dm = new DataManager(nuevo, List.of());
        assertNotNull(dm.getLoadWarning(), "debe avisar que el archivo estaba dañado");
        assertTrue(dm.getSubjects().isEmpty());

        try (var archivos = Files.list(nuevo.getParent())) {
            List<Path> respaldos = archivos.filter(p -> p.getFileName().toString().contains(".danado-")).toList();
            assertEquals(1, respaldos.size(), "debe quedar una copia del archivo dañado");
            assertEquals("{ esto no es json válido", Files.readString(respaldos.get(0), StandardCharsets.UTF_8));
        }
    }

    @Test
    void cargaUnJsonViejoSinLosCamposNuevos() throws IOException {
        Path archivo = tmp.resolve("viejo/planificador_datos.json"); Files.createDirectories(archivo.getParent()); Files.writeString(archivo, DATOS_EJEMPLO, StandardCharsets.UTF_8);
        DataManager dm = new DataManager(archivo, List.of());
        assertTrue(dm.getStudyLogs().isEmpty());
        assertEquals(25, dm.getPomodoroSettings().getWorkMinutes());
        assertNull(dm.getSubjects().get(0).getCourse());
    }

    @Test
    void guardaYRecargaLoNuevo() {
        Path archivo = tmp.resolve("nuevo/planificador_datos.json"); DataManager dm = new DataManager(archivo, List.of());
        dm.addSubject(new Subject("s1", "Física", "#000000", "", ""));
        dm.addStudyLog(new StudyLog("l1", "s1", null, null, "2026-10-25", "10:00", 25));
        dm.setPomodoroSettings(new PomodoroSettings(50, 10, 20, 3));
        Subject s = dm.getSubjects().get(0); s.getOrCreateCourse().getEvaluations().add(new Evaluation("e1", Evaluation.PARCIAL, 1, false, 7.5, null)); dm.saveData();
        DataManager otra = new DataManager(archivo, List.of());
        assertEquals(1, otra.getStudyLogs().size());
        assertEquals(50, otra.getPomodoroSettings().getWorkMinutes());
        assertEquals(7.5, otra.getSubjects().get(0).getCourse().getEvaluations().get(0).getGrade(), 1e-9);
    }

    @Test
    void marcarUnaSesionDeLaGuiaLaDejaEnElHistorial() {
        Path archivo = tmp.resolve("h/planificador_datos.json");
        DataManager dm = new DataManager(archivo, List.of());
        StudySession ss = new StudySession("x1", "2026-10-19", "09:00", "s1", "Integrales", 60, null, StudySession.ORIGEN_MANUAL);
        dm.addStudySession(ss);

        dm.setSessionCompleted(ss, true);
        assertEquals(1, dm.getStudyLogs().size());
        assertTrue(dm.getStudyLogs().get(0).isFromGuide());
        assertEquals(60, dm.getStudyLogs().get(0).getMinutes());

        dm.setSessionCompleted(ss, true); // no se duplica el mismo día
        assertEquals(1, dm.getStudyLogs().size());

        dm.setSessionCompleted(ss, false);
        assertTrue(dm.getStudyLogs().isEmpty());
    }

    @Test
    void elHechoQuedaEnLaFechaDeLaSesionYNoVence() {
        DataManager dm = new DataManager(tmp.resolve("f/planificador_datos.json"), List.of());
        StudySession ss = new StudySession("x1", "2026-10-19", "09:00", "s1", "Integrales", 60, null, StudySession.ORIGEN_MANUAL);
        dm.addStudySession(ss);

        dm.setSessionCompleted(ss, true);

        assertTrue(ss.isCompleted()); // la fecha es de hace semanas: sigue hecha
        assertEquals("2026-10-19", dm.getStudyLogs().get(0).getDate());
        assertEquals("guia_x1_2026-10-19", dm.getStudyLogs().get(0).getId());
    }

    @Test
    void moverUnaSesionHechaMueveSuEntradaDelHistorial() {
        DataManager dm = new DataManager(tmp.resolve("m/planificador_datos.json"), List.of());
        StudySession ss = new StudySession("x1", "2026-10-19", "09:00", "s1", "Integrales", 60, null, StudySession.ORIGEN_MANUAL);
        dm.addStudySession(ss);
        dm.setSessionCompleted(ss, true);

        dm.moverSesion(ss, java.time.LocalDate.of(2026, 10, 21));

        assertEquals("2026-10-21", ss.getDate());
        assertEquals(1, dm.getStudyLogs().size());
        assertEquals("2026-10-21", dm.getStudyLogs().get(0).getDate());
    }

    @Test
    void siSeCronometroLaSesionNoSeDuplicaAlMarcarla() {
        DataManager dm = new DataManager(tmp.resolve("c/planificador_datos.json"), List.of());
        StudySession ss = new StudySession("x1", "2026-10-19", "09:00", "s1", "Integrales", 60, null, StudySession.ORIGEN_MANUAL);
        dm.addStudySession(ss);
        StudyLog crono = new StudyLog("cron_x1_" + java.time.LocalDate.now() + "_a", "s1", null, "Integrales",
                java.time.LocalDate.now().toString(), "10:00", 30);
        crono.setSource("cronometro");
        dm.addStudyLog(crono);

        dm.setSessionCompleted(ss, true);

        assertEquals(1, dm.getStudyLogs().size());
        assertEquals(30, dm.getStudyLogs().get(0).getMinutes());
    }

    // ---- Gancho después de guardar ----

    @Test
    void alGuardarSeLlamaDespuesDeGuardar() throws IOException {
        Path archivo = tmp.resolve("g1/planificador_datos.json");
        DataManager dm = new DataManager(archivo, List.of());
        java.util.concurrent.atomic.AtomicInteger llamadas = new java.util.concurrent.atomic.AtomicInteger();
        java.util.concurrent.atomic.AtomicReference<String> visto = new java.util.concurrent.atomic.AtomicReference<>();
        dm.setAlGuardar(() -> {
            llamadas.incrementAndGet();
            try {
                visto.set(Files.readString(dm.getDataFolder().resolve("materias/m1.json"), StandardCharsets.UTF_8));
            } catch (IOException e) {
                visto.set("error");
            }
        });

        dm.addSubject(new Subject("m1", "Análisis", "#000000", "", ""));

        assertEquals(1, llamadas.get());
        assertTrue(visto.get().contains("Análisis"), "el oyente ve el archivo ya escrito");
        dm.setAlGuardar(null);
        dm.addSubject(new Subject("m2", "Física", "#000000", "", ""));
        assertEquals(1, llamadas.get(), "con null no se llama más");
    }

    @Test
    void alGuardarNoSeLlamaSiFallaElGuardado() throws IOException {
        Path bloqueo = tmp.resolve("bloqueo");
        Files.writeString(bloqueo, "soy un archivo, no una carpeta");
        DataManager dm = new DataManager(bloqueo.resolve("planificador_datos.json"), List.of());
        java.util.concurrent.atomic.AtomicInteger llamadas = new java.util.concurrent.atomic.AtomicInteger();
        java.util.List<String> errores = new java.util.ArrayList<>();
        dm.setSaveErrorListener(errores::add);
        dm.setAlGuardar(llamadas::incrementAndGet);

        java.io.PrintStream err = System.err;
        System.setErr(new java.io.PrintStream(java.io.OutputStream.nullOutputStream())); // el stack trace esperado
        try {
            dm.addSubject(new Subject("m1", "Análisis", "#000000", "", ""));
        } finally {
            System.setErr(err);
        }

        assertEquals(0, llamadas.get());
        assertEquals(1, errores.size(), "el aviso de error de guardado sigue funcionando");
    }

    @Test
    void unaExcepcionDelOyenteNoRompeElGuardado() throws IOException {
        Path archivo = tmp.resolve("g3/planificador_datos.json");
        DataManager dm = new DataManager(archivo, List.of());
        java.util.List<String> errores = new java.util.ArrayList<>();
        dm.setSaveErrorListener(errores::add);
        dm.setAlGuardar(() -> {
            throw new IllegalStateException("oyente roto");
        });

        assertDoesNotThrow(() -> dm.addSubject(new Subject("m1", "Análisis", "#000000", "", "")));

        assertTrue(Files.readString(dm.getDataFolder().resolve("materias/m1.json"), StandardCharsets.UTF_8).contains("Análisis"));
        assertTrue(errores.isEmpty());
    }

    @Test
    void sinOyenteElGuardadoNoCambia() throws IOException {
        Path archivo = tmp.resolve("g4/planificador_datos.json");
        DataManager dm = new DataManager(archivo, List.of());

        dm.addSubject(new Subject("m1", "Análisis", "#000000", "", ""));

        Path materias = dm.getDataFolder().resolve("materias");
        assertTrue(Files.readString(materias.resolve("m1.json"), StandardCharsets.UTF_8).contains("Análisis"));
        assertEquals(List.of("m1.json"), Files.list(materias)
                .map(p -> p.getFileName().toString()).sorted().toList(), "sin temporales ni archivos extra");
    }
}
