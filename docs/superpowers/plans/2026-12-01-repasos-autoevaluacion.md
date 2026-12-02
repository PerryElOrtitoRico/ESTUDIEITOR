# Repasos con autoevaluación — plan de implementación

> **Para agentes:** SUB-SKILL REQUERIDA: subagent-driven-development (recomendada) o executing-plans, tarea por tarea. Los pasos usan casillas (`- [ ]`).

**Objetivo:** que ESTUDIEITOR reconozca los repasos que manda la skill en el `.ics`, pida Mal / Regular / Bien al marcarlos hechos, lo guarde en `plan/<id>.json` y muestre los repasos flojos.

**Arquitectura:** tres campos opcionales nuevos en `StudySession` (`kind`, `taskId`, `rating`). El importador lee las marcas `[REPASO]` y `{id}`, y `DataManager.setSessionCompleted` recibe la nota. Un servicio nuevo, `RepasosFlojos`, calcula la lista de Progreso. Todo esto es Java puro y se copia solo a Android. La UI (Swing y Android) solo pide la nota y muestra.

**Tecnologías:** Java 21, Maven, Gson, JUnit 5, Swing + FlatLaf, Android (Gradle).

**Spec:** `docs/superpowers/specs/2026-12-01-repasos-autoevaluacion-design.md` (leerla antes de empezar).

**Rama:** `feat/repasos-autoevaluacion` (ya creada, con la spec y este plan). Nada de esto va a `main` hasta que Franco lo pida.

## Restricciones globales

- Sin dependencias nuevas.
- Valores exactos: `kind` = `"repaso"` o ausente; `rating` ∈ `"mal"`, `"regular"`, `"bien"` o ausente; `taskId` = `[A-Za-z0-9_-]+` o ausente.
- La autoevaluación se pide **solo** al marcar hecho un repaso; las sesiones de tema se marcan igual que hoy.
- Un `.ics` sin marcas se importa exactamente igual que hoy (los tests actuales de `ImportadorPlanTest` no cambian).
- No se manda nada nuevo al Panel.
- Comentarios y textos de la UI en español; commits `feat:`/`test:`/`docs:` con la descripción en español, **sin** Co-Authored-By ni "Generated with".
- PC y Android se instalan juntas: una versión vieja pierde los campos nuevos al guardar (límite conocido; va en el README).

## Puntos a revisar con cuidado

1. **Archivos `plan/*.json` viejos** (sin los campos nuevos): cargan con `kind`/`taskId`/`rating` en null y se ven como tema → test en la tarea 1.
2. **Mover un repaso evaluado** no puede borrar la nota: hoy `moverSesion` vuelve a llamar a `setSessionCompleted(session, true)` → test en la tarea 1.
3. **Reimportar** conserva un repaso hecho con su `rating` → test en la tarea 2.
4. **`{…}` mal formado** (`{t 4}`, `{}`): la sesión se importa, sin `taskId` y sin las llaves en el tema → test en la tarea 2.
5. **Cancelar la ventanita de nota** deja la casilla destildada: la UI vuelve a dibujar desde los datos → prueba manual en las tareas 4 y 5.

---

### Tarea 1: Campos nuevos en `StudySession` y nota en `DataManager`

**Archivos:**
- Modificar: `src/main/java/com/planificador/model/StudySession.java`
- Modificar: `src/main/java/com/planificador/service/DataManager.java:297-322` (`setSessionCompleted`, `moverSesion`)
- Test: `src/test/java/com/planificador/service/DataManagerTest.java`, `src/test/java/com/planificador/service/DataManagerCarpetaTest.java`

**Interfaces que deja:**
- `StudySession.KIND_REPASO = "repaso"`; `RATING_MAL = "mal"`, `RATING_REGULAR = "regular"`, `RATING_BIEN = "bien"`.
- `String getKind()`, `boolean isRepaso()`, `void setRepaso(boolean)` (en false también pone `rating = null`).
- `String getTaskId()`, `void setTaskId(String)`.
- `String getRating()`, `void setRating(String)`.
- `DataManager.setSessionCompleted(StudySession s, boolean done, String rating)`: marca igual que hoy. Si `done` y `s.isRepaso()`, guarda `rating`; si `!done`, pone `rating = null`. La versión de 2 parámetros queda y llama a la de 3 con `null`.

- [ ] **Paso 1: Tests que fallan** en `DataManagerTest`:

```java
@Test
void marcarUnRepasoGuardaLaNotaYDesmarcarLaBorra() {
    DataManager dm = new DataManager(tmp.resolve("r/planificador_datos.json"), List.of());
    StudySession ss = new StudySession("r1", "2026-12-03", "09:00", "s1", "Bernoulli", 20, null, StudySession.ORIGEN_ICS);
    ss.setRepaso(true);
    dm.addStudySession(ss);
    dm.setSessionCompleted(ss, true, StudySession.RATING_MAL);
    assertEquals("mal", ss.getRating());
    assertEquals(1, dm.getStudyLogs().size());
    dm.setSessionCompleted(ss, false);
    assertNull(ss.getRating());
    assertTrue(dm.getStudyLogs().isEmpty());
}

@Test
void unaSesionDeTemaNoGuardaNota() {
    // misma armada sin setRepaso: setSessionCompleted(ss, true, "bien") → getRating() == null
}

@Test
void moverUnRepasoEvaluadoConservaLaNota() {
    // repaso marcado con "regular"; moverSesion(ss, 2026-12-05) → getRating() == "regular", completed, 1 log con fecha nueva
}

@Test
void destildarRepasoBorraLaNota() {
    // repaso hecho con "bien"; ss.setRepaso(false) → isRepaso() false, getRating() null
}
```

En `DataManagerCarpetaTest`:
- `repaso_guardaYRecargaKindTaskIdYRating`: guardar un repaso con `taskId "t42"` y `rating "bien"`, recargar con un `DataManager` nuevo sobre la misma carpeta y comprobar los tres campos.
- `planViejoSinCamposNuevos_cargaComoTema`: escribir a mano `plan/p1.json` con el JSON de hoy (sin `kind`/`taskId`/`rating`), cargar y comprobar `isRepaso() == false`, `getTaskId() == null`, `getRating() == null`.

- [ ] **Paso 2:** `mvn test -Dtest=DataManagerTest,DataManagerCarpetaTest` → FALLA (no compila).
- [ ] **Paso 3:** Implementar los campos y los métodos de arriba. En `moverSesion`, guardar `session.getRating()` antes y pasarlo a `setSessionCompleted(session, true, nota)`. Gson no escribe los null (`CarpetaDatos` no usa `serializeNulls`), así que una sesión de tema queda en el JSON igual que hoy.
- [ ] **Paso 4:** `mvn test` → PASA (todo, incluidos los tests viejos).
- [ ] **Paso 5:** Commit `feat: repaso, id de tarea y autoevaluación en las sesiones del plan`.

### Tarea 2: Marcas `[REPASO]` y `{id}` en el importador

**Archivos:**
- Modificar: `src/main/java/com/planificador/service/ImportadorPlan.java` (patrón `ITEM` y `sesiones(...)`)
- Test: `src/test/java/com/planificador/service/ImportadorPlanTest.java`

**Usa:** `StudySession.setRepaso(boolean)`, `setTaskId(String)` de la tarea 1.

Regla: la viñeta es `• [REPASO]? <tema>, <N> min {<algo>}?`. `[REPASO]` sin importar mayúsculas. Si `<algo>` coincide con `[A-Za-z0-9_-]+` pasa a ser el `taskId`; si no, se descarta. En los dos casos las llaves no quedan en el tema. Ejemplo de patrón (lo podés ajustar):

```java
Pattern.compile("^•\\s*(\\[repaso\\]\\s*)?(.+?),\\s*(\\d+)\\s*min\\s*(?:\\{([^}]*)\\})?\\s*$", Pattern.CASE_INSENSITIVE)
```

- [ ] **Paso 1: Tests que fallan.** Armar un `.ics` chico con un bloque `Estudio Cálculo Numérico` cuya descripción tenga estas viñetas (escapadas como en `ICS`: `\\,` y `\\n`):
  - `• [REPASO] Raices de ecuaciones (cap. 11)\\, 20 min {t42}` + `Resultado: Responder 8 preguntas`
  - `• Interpolacion (cap. 13)\\, 60 min {t43}`
  - `• [repaso] Sistemas lineales\\, 15 min {t 4}`

  - `marcas_repasoYIdDeTarea`: 1ª → `isRepaso()`, `taskId "t42"`, tema `"Raices de ecuaciones (cap. 11)"`, 20 min, resultado `"Responder 8 preguntas"`. 2ª → `!isRepaso()`, `taskId "t43"`. 3ª → `isRepaso()`, `taskId null`, tema `"Sistemas lineales"`, 15 min.
  - `sinMarcas_todoEsTemaSinIdDeTarea`: con el `ICS` actual, todas las sesiones dan `!isRepaso()` y `getTaskId() == null`.
  - `reimportar_conservaUnRepasoHechoConSuNota`: en el plan hay un repaso `ics` de `HOY`, hecho y con `rating "mal"`; al importar, su id **no** está en `quitar()` y el objeto no cambia.
- [ ] **Paso 2:** `mvn test -Dtest=ImportadorPlanTest` → los nuevos FALLAN.
- [ ] **Paso 3:** Cambiar el patrón y `sesiones(...)`; ajustar los números de grupo.
- [ ] **Paso 4:** `mvn test` → PASA.
- [ ] **Paso 5:** Commit `feat: importar repasos e id de tarea del .ics`.

### Tarea 3: `RepasosFlojos`

**Archivos:**
- Crear: `src/main/java/com/planificador/service/RepasosFlojos.java`
- Test: `src/test/java/com/planificador/service/RepasosFlojosTest.java`

**Interfaces que deja:**
- `record Flojo(String subjectId, String tema, String rating, LocalDate fecha)`
- `static List<Flojo> de(List<StudySession> plan, LocalDate hoy)`: agrupa los repasos hechos con nota por materia + tema normalizado (usar `ImportadorPlan.normalizar`, que es package-private y está en el mismo paquete). De cada grupo toma el de fecha más nueva y lo deja si su nota es mal o regular y `fecha >= hoy - 30 días`. Orden: fecha descendente. El `tema` es el texto original de la sesión elegida.

- [ ] **Paso 1: Tests que fallan:**
  - `ultimoMal_aparece`: un repaso "Bernoulli" del 28/11 con `mal`, hoy 1/12 → 1 Flojo `(s1, "Bernoulli", "mal", 2026-11-28)`.
  - `despuesBien_noAparece`: "Bernoulli" `mal` el 20/11 y "bernoulli" `bien` el 28/11 → lista vacía.
  - `masDe30Dias_noAparece`: `regular` el 31/10, hoy 1/12 → vacía.
  - `temasYPendientes_noCuentan`: una sesión de tema hecha (sin nota) y un repaso pendiente → vacía.
  - `ordenDelMasReciente`: dos temas flojos del 25/11 y del 29/11 → primero el del 29/11.
- [ ] **Paso 2:** `mvn test -Dtest=RepasosFlojosTest` → FALLA.
- [ ] **Paso 3:** Implementar.
- [ ] **Paso 4:** `mvn test` → PASA.
- [ ] **Paso 5:** Commit `feat: repasos flojos por tema`.

### Tarea 4: Pantallas de la PC (Swing)

**Archivos:**
- Crear: `src/main/java/com/planificador/ui/NotaRepaso.java`
- Modificar: `src/main/java/com/planificador/ui/WeeklyPanel.java` (`textoSesion` en l.227, casilla en l.194, formulario en l.380-442)
- Modificar: `src/main/java/com/planificador/ui/TodayPanel.java:117-123` (casilla)
- Modificar: `src/main/java/com/planificador/ui/StatsPanel.java` (sección nueva al final de `refresh()`)

**Usa:** tareas 1 y 3.

- `NotaRepaso.pedir(Component padre, StudySession s) -> String`: `JOptionPane.showOptionDialog` con el mensaje `"¿Cómo te fue con el repaso de " + tema + "?"`, título `"Repaso"` y opciones `Mal`, `Regular`, `Bien`, `Cancelar`. Devuelve la constante `RATING_*` o `null` si cancela o cierra la ventana.
- `NotaRepaso.marcar(Component padre, StudySession s, boolean marcada) -> boolean`: concentra lo de las dos casillas. Si se marca un repaso, pide la nota; si se cancela, devuelve false y no toca nada. Si no, llama a `DataManager.setSessionCompleted(s, marcada, nota)` y devuelve true. TodayPanel y WeeklyPanel la usan y después refrescan siempre (así la casilla vuelve a quedar como dicen los datos).
- `textoSesion`: anteponer `🔁 ` al tema si `isRepaso()`; si tiene nota, agregar `" · " + rating` después de los minutos.
- Formulario: `JCheckBox "Repaso"` tildada según `isRepaso()`. En la alta, `setRepaso(casilla)`; en la edición, `setRepaso(casilla)` (que ya borra la nota al destildar).
- StatsPanel: si `RepasosFlojos.de(plan, hoy)` no está vacía, un título `"Repasos flojos"` y, agrupado por materia (nombre o "General"), una línea por Flojo: `tema + " — " + rating + ", " + dd/MM`.

- [ ] **Paso 1:** Implementar.
- [ ] **Paso 2:** `mvn test` → PASA (incluido `PantallasTest`, que dibuja todas las pantallas).
- [ ] **Paso 3:** Commit `feat: autoevaluación de repasos y repasos flojos en la PC`.
- [ ] **Paso 4 (para Franco, a mano):** crear a mano una sesión con **Repaso** tildado para hoy → en Hoy aparece con 🔁. Marcarla → sale la ventanita; **Cancelar** → la casilla sigue destildada. Marcar de nuevo y elegir **Mal** → aparece `· mal` y en Progreso, "Repasos flojos". Desmarcar → desaparece la nota. Marcar una sesión de tema → no pregunta nada.

### Tarea 5: Android

**Archivos:**
- Modificar: `android/app/src/main/java/com/planificador/app/ui/SesionDialogo.java` (texto de `tarjeta`, casilla y formulario `abrir`)
- Modificar: `android/app/src/main/java/com/planificador/app/ui/ProgresoFragment.java` (sección al final de `dibujar`)

**Usa:** tareas 1 y 3 (llegan copiadas por la tarea `copiarCompartido`).

- Casilla de la tarjeta: si se marca y `actual.isRepaso()`, abrir un `AlertDialog` con el título `"¿Cómo te fue con el repaso de <tema>?"`, `setItems` con `Mal`, `Regular` y `Bien`, y el botón negativo `Cancelar`. Al elegir, `setSessionCompleted(actual, true, RATING_*)` y `despues.run()`. Cancelar, o tocar afuera, solo hace `despues.run()`, que vuelve a dibujar la casilla destildada.
- Texto de la tarjeta: el mismo `🔁 ` y `· nota` que en la PC.
- Formulario: una casilla `Repaso` (`CheckBox`, puede ser `Vistas.casilla`) con el mismo comportamiento que en la PC.
- Progreso: `Vistas.subtitulo(c, "Repasos flojos")` y una tarjeta por materia con sus líneas, solo si la lista no está vacía.

- [ ] **Paso 1:** Implementar.
- [ ] **Paso 2:** `cd android && ./gradlew test assembleDebug` → BUILD SUCCESSFUL.
- [ ] **Paso 3:** Commit `feat(app): autoevaluación de repasos y repasos flojos en Android`.
- [ ] **Paso 4 (para Franco, a mano):** `./gradlew installDebug` y repetir en el celular la prueba de la tarea 4.

### Tarea 6: README y cierre

**Archivos:** `README.md`

- [ ] **Paso 1:** En Funciones, un ítem **🔁 Repasos**: las marcas del `.ics` (`[REPASO]`, `{id}`), la nota Mal/Regular/Bien al marcar, dónde queda (`plan/<id>.json`: `kind`, `taskId`, `rating`) y que la skill lo lee de ahí; Repasos flojos en Progreso; que hay que instalar la PC y el celular juntos.
- [ ] **Paso 2:** `mvn test` y `cd android && ./gradlew test` → los dos PASAN.
- [ ] **Paso 3:** Commit `docs: repasos con autoevaluación en el README`.

## Fuera de este plan (tarea aparte, otro lugar)

La skill `planificador-semanal` (`~/.claude/skills/planificador-semanal`) y su `validar-plan.jar`: permitir `REPASO` fuera de la semana previa, agendar los repasos a +1/+3/+7/+14 días, escribir `[REPASO]` y `{<id de tarea>}` en las viñetas del `.ics` y, al reprogramar, leer `~/Documentos/Carpeta personal/Estudieitor/Datos/plan/*.json` (`taskId`, `completed`, `rating`).
