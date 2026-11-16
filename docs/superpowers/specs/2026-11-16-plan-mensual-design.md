# Plan mensual importado del planificador semanal — diseño

Fecha: 2026-11-16. Estado: **borrador para que Franco apruebe**. Parte de lo acordado el 9/11 (bitácora `PLANIFICADOR-09-11-2026`).

## Por qué

La skill `planificador-semanal` ya arma qué estudiar, a qué hora y con qué resultado esperado, y lo deja en `~/.local/share/planificador-semanal/estructura-semanal.ics`. Hoy hay que volver a cargarlo a mano en la Guía semanal de ESTUDIEITOR, que además es una grilla que se repite igual todas las semanas y no sabe de fechas.

## Qué cambia

1. **El plan es por fecha.** Cada sesión planeada tiene fecha, hora, materia, tema, minutos y resultado esperado. Reemplaza a la grilla semanal repetida.
2. **Calendario mensual** para ver y editar el plan: cada día muestra cuántas sesiones y minutos tiene; al tocar un día se ven sus sesiones y se pueden agregar, editar, mover a otra fecha y borrar.
3. **La Guía semanal pasa a ser una vista** de una semana del plan (◀ ▶ para cambiar de semana). Editar desde la Guía edita el plan.
4. **Hoy** muestra lo planeado para la fecha de hoy, ordenado por hora, con su resultado esperado, la casilla de hecha y ▶ Cronómetro.
5. **Importar el `.ics`** desde la PC (botón en el calendario mensual).
6. **Tiempo y Progreso:** el "planeado" de cada semana sale del plan de esa semana.

No cambia: Materias, Cursada, Fechas clave (salvo que el importador agrega fechas), Pomodoro, Historial, lo que se manda al Panel.

## Datos

Carpeta sincronizada (`Estudieitor/Datos/`), un archivo por sesión planeada, como el resto:

`plan/<id>.json`

| Campo | Qué es |
|---|---|
| `id` | UUID |
| `date` | `AAAA-MM-DD` |
| `startTime` | `HH:mm` en hora local; puede faltar (sesión sin hora, va al final del día) |
| `subjectId` | materia |
| `topicDescription` | tema, texto libre |
| `durationMinutes` | minutos planeados |
| `expectedResult` | resultado esperado; puede faltar |
| `completed` | hecha o no. Queda en esa fecha: ya no vence al cambiar la semana |
| `origin` | `ics` o `manual` |

- **Empezamos de cero:** la grilla actual deja de mostrarse. Los archivos de `guia/` no se borran ni se leen más. El historial no se toca.
- Regla de sincronización igual que materias y fechas: gana el último cambio guardado. Solo se escribe el archivo de la sesión que cambió.
- El campo nuevo se agrega en la PC y en Android **a la vez** (límite conocido del diseño del 8/11).

## Marcar como hecha

- Marcar una sesión planeada como hecha crea una sesión en el Historial con la **fecha de la sesión planeada** y sus minutos planeados, origen `guia` e id derivado del id del plan y su fecha (`guia_<id>_<fecha>`), así marcar dos veces o en dos dispositivos no duplica.
- Si esa sesión ya se cronometró con ▶ Cronómetro desde Hoy o la Guía, no se crea otra: queda la cronometrada (con sus minutos reales) y la planeada se marca hecha. Es la misma regla que ya usa la Guía hoy.
- Desmarcar borra esa sesión del Historial, no la cronometrada.

## Importar el `.ics` (solo PC)

Botón **Importar plan (.ics)** en el calendario mensual. Propone por defecto `~/.local/share/planificador-semanal/estructura-semanal.ics` y deja elegir otro archivo.

- **Bloques de estudio:** solo los eventos cuyo título empieza con `Estudio `. El resto del título es la materia. Cada ítem de la descripción con la forma `• tema (ref), N min` seguido de `Resultado: …` pasa a ser una sesión planeada con esos minutos y ese resultado. La primera empieza a la hora del bloque y las siguientes a continuación.
- **Hora:** el `.ics` viene en UTC (`…Z`) y se pasa a la hora local de la PC (12:00Z son las 9:00).
- **Se ignoran:** Perro, Gimnasio, Running, Limpieza, Recados, Traslado, Meal prep y cualquier otro título.
- **Fechas clave:** `EXAMEN <Materia>` y `Consulta <Materia> …` se agregan a Fechas clave con esa fecha, sin repetir si ya hay una con la misma fecha y el mismo título.
- **Materias:** se buscan por nombre sin importar tildes ni mayúsculas. La que no existe se crea sola (hoy pasaría con "Cálculo Numérico" y "Tecnología Mecánica").
- **Reimportar:** lo anterior al día en que se importa queda igual. Desde ese día en adelante, las sesiones de origen `ics` que siguen pendientes se reemplazan por las del archivo nuevo. Las hechas, las cronometradas y las de origen `manual` se conservan. Si una sesión nueva coincide con una conservada (misma fecha, materia y tema), no se agrega de nuevo.
- Antes de aplicar, una ventana muestra el resumen: cuántas sesiones se agregan, cuántas se reemplazan, qué materias se crean y qué fechas clave se suman, con **Importar** y **Cancelar**.
- Un bloque de estudio cuya descripción no se puede leer se importa como una sola sesión con la duración del bloque y sin tema, y se avisa en el resumen.

## Pantallas

| Pantalla | PC (Swing) | Android |
|---|---|---|
| Calendario mensual | Nueva. Grilla del mes con ◀ ▶; el día elegido muestra sus sesiones con Agregar / Editar / Mover / Borrar; botón Importar plan (.ics) | Igual, sin el botón de importar |
| Guía semanal | Pasa a mostrar la semana elegida del plan (◀ ▶), con los mismos botones de siempre | Igual |
| Hoy | Sesiones de la fecha de hoy por hora, con resultado esperado, casilla y ▶ Cronómetro | Igual |
| Tiempo / Progreso | El planeado sale del plan de cada semana | Igual |

Dónde va el calendario mensual: dentro de la pantalla de la Guía, con un selector **Semana | Mes** arriba. Así no se suma una pestaña (en Android ya hay cinco).

## Lógica compartida y tests

La lógica nueva es Java puro (se comparte con Android como hoy) y se prueba con JUnit:

- `LectorIcs`: leer eventos (líneas plegadas, `\,` y `\n` escapados, UTC a hora local).
- `ImportadorPlan`: de eventos a sesiones, fechas clave y materias a crear; reglas de reimportación; resumen previo.
- `PlanSemana` / `PlanMes`: sesiones de una semana o un mes, totales por día y por materia.
- `MarcadoHecha`: crear, no duplicar y borrar la sesión del Historial.

La interfaz se prueba a mano con una lista de clics.

## Etapas

1. Modelo `plan/`, lógica compartida, importador y sus tests (PC).
2. Pantallas de la PC: calendario mensual, Guía, Hoy, Tiempo y Progreso.
3. Pantallas de Android.

## Límites conocidos

- El importador depende del formato que escribe hoy la skill `planificador-semanal` (título `Estudio <Materia>` y viñetas `• tema (ref), N min / Resultado: …`). Si la skill cambia el formato, hay que ajustar el lector.
- El `.ics` de hoy trae una sola semana: el calendario mensual se va llenando semana a semana con cada importación.
- Importar es solo desde la PC; el celular y la tablet reciben el plan por Syncthing.
- Editar la misma sesión planeada en dos dispositivos sin conexión: gana el último cambio.
