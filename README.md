# ESTUDIEITOR (antes PLANIFIQUEITOR, Planificador de estudio)

Aplicación nativa de escritorio desarrollada en **Java (Swing + el tema común de FrancOS, `francos-ui`)** para la gestión completa de plan de estudio universitario, materias, guía semanal y fechas importantes.

La ventana sigue el estilo común de FrancOS: barra lateral con las secciones (Hoy, Guía semanal, Materias, Fechas clave, Progreso, Tiempo, Cursada, Historial), barra de herramientas con el título, las horas de la semana y la acción principal en azul, y una píldora ámbar si hay copias en conflicto o envíos al panel esperando. Claro u oscuro según el sistema (se detecta al abrir). Lo hecho se marca con ✓ y lo pendiente con ○.

## ✨ Funciones
- **Hoy**: lo planeado para hoy y la **cuenta regresiva** de las fechas importantes de los próximos 30 días ("Primer parcial (Mecánica de Fluidos) en 6 días"; en rojo las de 7 días o menos).
- **Plan de estudio por fecha** (sección Guía semanal): cada sesión tiene fecha, hora, materia, tema, minutos y resultado esperado. Se ve de a una **Semana** o de a un **Mes** (◀ ▶ y **Hoy**); en el mes, al elegir un día se ven sus sesiones. **Editar** deja cambiar la fecha (mueve la sesión). Marcar una sesión como hecha la deja en el Historial con la fecha de la sesión, y ya no vence al cambiar la semana.
- **Importar plan (.ics)** (solo en la PC): lee el archivo de la skill `planificador-semanal` (por defecto `~/.local/share/planificador-semanal/estructura-semanal.ics`). Cada viñeta `• tema (ref), N min` con su `Resultado:` de un bloque `Estudio <Materia>` pasa a ser una sesión; `EXAMEN …` y `Consulta …` van a Fechas clave; el resto se ignora. Las materias se buscan sin importar tildes ni mayúsculas y las que faltan se crean. Lo anterior al día en que importás no se toca; de ese día en adelante se reemplazan solo las sesiones importadas que siguen pendientes (las hechas, las cronometradas y las cargadas a mano quedan). Antes de aplicar muestra un resumen con **Importar** y **Cancelar**.
- **Materias** (unidades y temas), **Fechas clave** y **Progreso**, como antes (Progreso cuenta el plan de esta semana).
- **🍅 Pomodoro** (botón en Hoy y en la barra de Tiempo): elegís materia y, si querés, tema; ciclos de 25 min de estudio y 5 de descanso, con un descanso largo de 15 cada 4 ciclos. Los cuatro valores se cambian con **⚙ Ajustes**. Al terminar cada fase el reloj se frena y suena un aviso. Cada ciclo de estudio terminado se guarda como sesión de estudio (`studyLogs`); saltear una fase no guarda nada.
- **📝 Nota de la sesión**: en el Pomodoro y en el cronómetro hay un campo opcional ("hice 5 ejercicios de la guía 3") que se guarda con la sesión; en **Historial** se ve en la columna Nota y se cambia con **Editar nota…**.
- **⏳ Tiempo**: por materia, lo estudiado con el Pomodoro en la semana elegida contra lo planeado en el plan de esa semana, y una tabla de las últimas 8 semanas.
- **🎓 Cursada**: por materia cargás las reglas (asistencia mínima, nota para regularizar y para promocionar, cantidad de parciales, cuáles tienen recuperatorio y cuántas clases tiene el cuatrimestre), las notas de parciales, recuperatorios y TP, y la asistencia de cada clase. Calcula la condición (**promoción, regular, libre o en curso**) y cuánto falta ("Podés faltar 2 clases más", "Parcial 2: falta rendir (necesitás 6 para regularizar y 8 para promocionar)").

### Reglas de cursada que usa el cálculo
- Asistencia = presentes / clases registradas. Si se cargó la cantidad de clases del cuatrimestre: faltas permitidas = ⌊clases × (100 − mínimo) / 100⌋ y queda libre si las supera. Si no se cargó: queda libre si el porcentaje actual es menor al mínimo.
- Un recuperatorio **reemplaza** la nota del parcial (aunque sea más baja). Si hay dos notas del mismo parcial, vale la última cargada.
- Un parcial desaprobado con recuperatorio todavía sin rendir está "a recuperar" (en curso); sin recuperatorio, o con el recuperatorio desaprobado, deja **libre**.
- **Promoción**: todos los parciales con nota ≥ la de promoción y la asistencia al día. **Regular**: todos ≥ la de regularizar. **En curso**: falta rendir o recuperar algún parcial, o faltan clases por registrar.
- Los TP se cargan y se muestran, pero no cambian la condición.

## 🚀 Requisitos
- Java JDK 21.
- Maven 3.6+.
- La librería `panel:sync-core:1.0.0-SNAPSHOT`, que no está en ningún repositorio público: vive en el repo `Panel` (`~/Escritorio/Hobbies/programacion/Proyectos/FrancOS/PANEL`, rama `main`) y hay que instalarla en el Maven local antes de compilar. Desde la carpeta de ese repo:

```bash
mvn -q -pl sync-core -am install -DskipTests
```

En un clon limpio o en otra PC, `mvn compile` falla con un error de `panel:sync-core` sin resolver hasta que se haga esto. Después, desde la carpeta del Planificador, se compila como se explica abajo.

## 🛠️ Cómo Compilar y Ejecutar

### Opción 1: Ejecutar directamente con Maven
```bash
mvn clean compile exec:java -Dexec.mainClass="com.planificador.Main"
```

### Opción 2: Generar JAR Ejecutable y ejecutar
```bash
mvn clean package
java -jar target/planificador-estudio-desktop-1.0.0-jar-with-dependencies.jar
```

## 💾 Dónde se guardan los datos
Los datos viven en una carpeta que sincroniza **Syncthing** con el celular y la tablet:

```
~/Documentos/Carpeta personal/Estudieitor/Datos/
├── sesiones/<id>.json    una sesión de estudio (ciclo de Pomodoro, cronómetro o sesión de la guía hecha)
├── materias/<id>.json    una materia con sus unidades, temas y cursada
├── plan/<id>.json        una sesión planeada del plan por fecha
├── guia/                 grilla semanal vieja: ya no se lee ni se escribe (queda como estaba)
├── fechas/<id>.json      una fecha importante
├── ajustes/pomodoro.json ajustes del Pomodoro
└── .stignore             "*.tmp": Syncthing no copia los temporales de escritura
```

- **Un archivo por cosa.** Las sesiones nunca chocan entre dispositivos: cada una es un archivo nuevo, así que lo estudiado en la tablet y en el celular sin conexión se suma solo.
- **Solo se escribe lo que cambió**, a un temporal y después se reemplaza.
- **No se pisa lo que cambió en otro dispositivo.** Si con el programa abierto llega por Syncthing un cambio a algo que también editaste, ese archivo no se toca, se carga la versión que llegó y aparece un aviso para repetir el cambio. Al volver a la ventana del programa se relee la carpeta.
- **Copias de conflicto.** Si dos dispositivos editaron lo mismo sin conexión, Syncthing se queda con la versión más nueva y guarda la otra como `*.sync-conflict-*.json`. El programa las ignora y el título de la ventana dice cuántas hay.
- **Archivos que no se pueden leer** (dañados, sin `id`, o cuyo nombre no es el de su `id`) se saltean, se avisan y nunca se pisan ni se borran. Mientras haya alguno, no se mandan borrados al Panel.

### Migración desde la versión anterior
Antes todo estaba en `~/.local/share/planificador-estudio/planificador_datos.json` (o `$XDG_DATA_HOME/planificador-estudio/`). Al primer inicio, si la carpeta nueva está vacía, ese archivo se pasa a archivos sueltos **una sola vez**: queda la marca `migrado-a-carpeta` junto al JSON, y el JSON **no se borra** (queda como respaldo, pero el programa ya no lo usa). Si la migración falla a medias, se deshace, los datos quedan en memoria y se escriben en el próximo guardado o al volver a la ventana. Si el JSON no se puede leer, se guarda una copia `planificador_datos.json.danado-<fecha>` y el programa arranca vacío.

Lo del Panel (`panel-cliente.properties`, con el token, `panel-cola.jsonl` y `panel-estado.json`) sigue en `~/.local/share/planificador-estudio/` y **no** se sincroniza.

### Sincronizar con el celular y la tablet (Syncthing)
1. En la PC, en la interfaz de Syncthing (`http://127.0.0.1:8384`), **Agregar carpeta**: etiqueta `Estudieitor (datos)`, ID `estudieitor-datos`, ruta `~/Documentos/Carpeta personal/Estudieitor/Datos`. En **Compartir**, tildá `Celular`, `TB330FU` y `server-franco`.
2. En el servidor (`server-franco`), aceptá la carpeta en la ruta que prefieras. Al estar siempre prendido, hace de punto de encuentro aunque la PC esté apagada.
3. En el celular y en la tablet, aceptá la carpeta en `Documents/Estudieitor/datos` (es la ruta que va a usar la app de Android).
4. Conviene abrir el programa en la PC **antes** de compartir la carpeta, así la migración ya está hecha.

## Panel

El Planificador puede mandar lo que estudiás al **Panel**, el servidor personal donde se junta la actividad de gimnasio, running, estudio y demás (repo `Panel`). Es opcional: sin configurar, el programa funciona igual que siempre.

### Qué se manda y cuándo

- **Después de cada guardado** (y una vez al abrir el programa) se compara lo que tenés con lo que ya se mandó y se envía solo la diferencia. El envío corre en segundo plano: si el panel falla, el guardado no se entera.
- **La primera vez que lo activás se manda todo el historial** que ya tenías.
- **Estudio**: un registro **por materia y por día** que suma todos los ciclos del Pomodoro, cronómetros y sesiones de la guía marcadas ese día. En el panel aparece en el área Estudio con los minutos del día y, en el detalle, los temas estudiados. Un día que se queda sin minutos se borra del panel.
- **Fechas importantes**: **todas** (parcial, final, TP y entrega), como eventos del calendario del panel. Cada una lleva su tipo y, si tiene materia, los minutos que llevás estudiados de esa materia hasta hoy (o hasta la fecha del evento, si ya pasó). Si hay varias el mismo día, el panel muestra todas.
- **Notas de parciales** (con sus recuperatorios; los TP no): una por cada parcial con nota, como resultado de la métrica de la materia. Si un parcial tiene recuperatorio, vale el recuperatorio aunque sea más bajo que la nota original. Una nota sin fecha se manda con el día en que el programa la vio por primera vez.
- **Borrar en el Planificador borra en el panel**: un ciclo, una sesión de la guía desmarcada, una fecha importante, una nota o una materia desaparecen también de allá en el siguiente envío.

### Cómo configurarlo

Menú **Panel → Conexión con el panel…** y completá:

- **Dirección del panel**, por ejemplo `http://192.168.1.13:7070`.
- **Token** del dispositivo (campo de contraseña; la casilla **Mostrar** lo deja ver; no se escribe en ningún mensaje).
- **Dispositivo** (por ejemplo `pc`; el servidor igual lo reemplaza por el del token).
- La casilla **Enviar al panel**, que se puede destildar para pausar el envío sin perder la configuración.

Los botones son **Probar conexión**, **Reenviar todo al panel**, **Guardar** y **Cancelar** (y **Confirmar borrados**, que solo aparece cuando hay borrados retenidos; ver más abajo). **Probar conexión** verifica la dirección y el token sin guardar. **Reenviar todo al panel** olvida lo ya mandado y vuelve a mandar todo el historial, con la conexión que está guardada (no con lo que esté escrito sin guardar); sirve, por ejemplo, después de borrar cosas a mano en el panel. Como olvida lo mandado, **no borra** del panel lo que hayas borrado en el Planificador mientras el panel estaba apagado: esos registros ya no figuran en la memoria y quedan en el panel hasta que los quites a mano.

### Dónde queda

Junto al archivo de datos, en `~/.local/share/planificador-estudio/` (o `$XDG_DATA_HOME/planificador-estudio/`):

- `panel-cliente.properties`: dirección, token, dispositivo y si se envía (permisos 600 cuando el sistema lo permite).
- `panel-cola.jsonl`: lo que todavía no llegó al panel. Solo existe si la conexión está activa.
- `panel-estado.json`: lo último que se mandó de cada registro y las fechas recordadas de las notas sin fecha. Si se borra o se daña, el programa vuelve a mandar todo (los envíos son idempotentes). También recuerda **a qué dirección del panel pertenece** lo que mandó: si la dirección activa cambia (incluso si en el medio guardaste con «Enviar al panel» destildado y lo volviste a activar), el programa manda todo de nuevo al servidor nuevo y descarta las marcas de borrado viejas. Un archivo de estado de una versión anterior, sin dirección, adopta la actual sin reenviar nada.

**Sin configuración no cambia nada**: si falta la dirección o el token, o la casilla está destildada, no se crean estos archivos, no se usa la red y no aparece ningún aviso.

### Si el panel está apagado

El guardado no se interrumpe: lo que no se pudo entregar queda en `panel-cola.jsonl` y un hilo en segundo plano lo reintenta con espera creciente hasta que el panel vuelva (también al abrir el programa de nuevo).

### Guardas contra borrados por error

Para no vaciar el panel por un problema local, a veces el programa manda lo nuevo y lo que cambió pero **no manda borrados**:

- **Archivo de datos dañado al abrir**: el programa arranca vacío y avisa; no se borra nada del panel mientras dure esa sesión. Se levanta recién al reiniciar, cuando el archivo carga bien.
- **No quedó nada para mandar** (los datos están vacíos pero el panel todavía tiene registros vivos del Planificador): no se borran. Se levanta sola apenas hay algo para mandar.
- **Borrado masivo**: si en un envío habría que borrar del panel **10 registros o más, o la mitad o más de los que el programa tiene mandados**, no se manda ningún borrado (lo nuevo y lo cambiado sí), se anota un aviso en el registro y la ventana **Panel → Conexión con el panel…** muestra «Hay N borrados retenidos por seguridad en el panel.» con el botón **Confirmar borrados**. Si de verdad querías borrar todo eso, apretá el botón; si fue un error (por ejemplo un archivo de datos reemplazado), arreglá los datos y los registros retenidos dejan de estar pendientes en el siguiente envío. Mientras tanto se vuelven a intentar en cada envío.
- **No se pudo armar una parte de los datos** (por ejemplo una fecha o una nota con datos inválidos): no se borran en ese envío. Se levanta sola en el primer envío en que todo se arma completo.

### Cosas a tener en cuenta

- **El panel refleja al programa, no al revés**: si restaurás una copia vieja de la carpeta de datos (o borrás archivos de ella), todo lo que es más nuevo que esa copia desaparece del panel (sujeto a la guarda de borrado masivo). Los registros borrados así quedan marcados como borrados, no destruidos: si volvés a poner los datos más nuevos y el programa guarda o sincroniza de nuevo, vuelven a aparecer.
- **Solo la PC le manda al Panel.** Lo que registrás en el celular o la tablet llega al Panel cuando la PC lo recibe por Syncthing y el programa está abierto (al abrirlo o al volver a la ventana). El token no está en la carpeta sincronizada.

### Qué muestra el panel

- **Estudio**: cada día con estudio es una celda del calendario del área Estudio; el detalle del día lista, por materia, los minutos y los temas.
- **Fechas importantes**: aparecen en el calendario del mes (el texto de cada evento, en la celda del día) y en el detalle del día, que además muestra la nota "Llevás X de estudio en la materia".
- **Notas**: sirven para crear una **meta** en el panel, por ejemplo "aprobar Mecánica de Fluidos" de 0 a la nota de aprobación, con la métrica `nota:<clave de la materia>`. El panel toma la **mejor** nota registrada para esa métrica como progreso; es una limitación conocida (no distingue entre parciales).

La clave sale del nombre de la materia: minúsculas, sin tildes, y todo lo que no sea letra o número pasa a un guion (sin guiones en los extremos). Ejemplos: `Mecánica de Fluidos` → `nota:mecanica-de-fluidos`, `Análisis Matemático II` → `nota:analisis-matematico-ii`. Una materia cuyo nombre no deja ninguna clave no manda notas. Si renombrás una materia, su clave cambia: sus notas se reenvían con la clave nueva en el siguiente guardado, pero una meta creada con la clave vieja deja de moverse y hay que crearla de nuevo con la clave nueva.

### Probar de punta a punta

La prueba `PanelExtremoAExtremoManualTest` arma datos de ejemplo con las clases reales (carpeta temporal, nunca tus datos), los manda a un panel de verdad y verifica lo que quedó: estudio por materia y día, fechas, notas y progreso de la meta, que sincronizar de nuevo no duplica nada, el borrado de un ciclo y de un día entero, y el caso del panel caído. Solo corre si están definidas `PANEL_E2E_URL` y `PANEL_E2E_TOKEN`; con `mvn test` común se omite sola.

La prueba **deja en el panel sus propios registros**, con ids y nombres únicos de cada corrida (no los borra: el sincronizador no borra si no queda nada para mandar), así que conviene correrla contra el panel de demostración descartable y no contra el panel de verdad. Solo borra la meta que crea.

Levantar un panel de demostración (en el repo `Panel`; usa una base temporal en el puerto 8099 con token `demo`, y se detiene con Ctrl+C):

```bash
cd ~/Escritorio/Hobbies/programacion/Proyectos/FrancOS/PANEL && scripts/demo.sh
```

Correr la prueba contra ese panel, desde otra terminal y en la carpeta del Planificador:

```bash
PANEL_E2E_URL=http://localhost:8099 PANEL_E2E_TOKEN=demo mvn test -Dtest=PanelExtremoAExtremoManualTest
```

## 📱 App de Android
Para el celular y la tablet, con el mismo control que la PC. Lee y escribe la misma carpeta, así que lo que hacés en un lado aparece en el otro por Syncthing. Funciona sin internet y sin cuenta.

Abajo hay cinco pestañas: **Hoy · Reloj · Guía · Historial · Más**.
- **Hoy**: la cuenta regresiva de los próximos 30 días y las sesiones del plan para la fecha de hoy, por hora y con su resultado esperado, para marcarlas, editarlas, borrarlas o largar su cronómetro (**▶ Cronómetro**).
- **Reloj**: Pomodoro y cronómetro con materia, tema y nota.
- **Guía**: el plan de la semana elegida (◀ **Hoy** ▶) con un **+** por día, o el del mes con **Ver mes**: al tocar un día se ven sus sesiones. Importar el `.ics` se hace en la PC; el plan llega por Syncthing.
- **Historial**: el calendario del mes, con la nota editable de cada sesión.
- **Más**: Materias (unidades y temas), Fechas clave, Progreso, Tiempo, Cursada (reglas, notas y asistencia) y Ajustes del Pomodoro.

El cronómetro de una sesión de la guía guarda la sesión con el mismo id que en la PC (`cron_<sesión>_<fecha>_…`). Así, marcarla como hecha ese día no duplica los minutos.

### Requisitos e instalación
- Android 14 o más nuevo, con depuración USB activada.
- En la PC: el SDK de Android en `~/Android/Sdk` (`android/local.properties` con `sdk.dir=…`, que no se sube al repo).
- El código de `model` y `service` de la PC se copia solo al compilar (tarea `copiarCompartido`): las reglas son las mismas en los dos.

```bash
cd android && ./gradlew test installDebug
```

La primera vez pide **acceso a todos los archivos** (para leer `Documents/Estudieitor/datos`, la carpeta de Syncthing) y permiso para mostrar notificaciones. Sin el permiso de archivos no lee ni escribe nada.

### El reloj con la pantalla bloqueada
- Mientras corre, hay una notificación con la cuenta regresiva y un botón **Pausar**. Al terminar cada fase suena, vibra y frena, igual que en la PC.
- Si Android cierra la app, una alarma termina la fase a su hora y guarda el ciclo.
- **Si el teléfono se apaga o se reinicia** con el reloj andando, al prenderlo se guardan los minutos de estudio hasta el último momento en que se supo que andaba (se anota cada 30 s). Menos de 1 minuto no se guarda, y los descansos tampoco.
- Lo que se guarda en el teléfono y no se sincroniza (el estado del reloj) queda en el almacenamiento interno de la app.

## 🧪 Tests
```bash
mvn test
cd android && ./gradlew test   # la app de Android
```
Los tests nunca tocan los datos reales: usan carpetas temporales (`XDG_DATA_HOME` apunta a `target/` y `java.awt.headless=true`). `PantallasTest` arma y dibuja todas las pantallas sin abrir ventanas; con `-Dcapturas=<carpeta>` guarda una imagen de cada una.

Esta etapa la programaron modelos locales (qwen3.5-9b y Gemma 4 E4B) con Claude diseñando y evaluando: ver `docs/llm/`.

## 📂 Estructura del Proyecto
- `com.planificador.Main`: Punto de entrada de la aplicación.
- `com.planificador.panel`: conexión con el Panel (`RegistrosPanel`, `PanelSincronizador`, `EstadoPanel`).
- `com.planificador.model`: Modelos de datos (Subject, Unit, Topic, StudySession, ImportantDate; nuevos: StudyLog, PomodoroSettings, CourseRules, CourseTracking, Evaluation, AttendanceRecord).
- `com.planificador.service`: `DataManager` (JSON) y la lógica nueva, sin Swing y con tests: `Countdown`, `StudyTimeStats`, `PomodoroEngine`, `StudyLogFactory`, `CourseStatusCalculator`.
- `com.planificador.ui`: Swing (MainWindow, TodayPanel, WeeklyPanel, SubjectsPanel, DatesPanel, StatsPanel, TimerDialog; nuevos: CountdownPanel, PomodoroPanel, PomodoroDialog, StudyTimePanel, CoursePanel, CourseRulesForm, EvaluationForm).

```mermaid
classDiagram
    Subject "1" --> "0..1" CourseTracking : course
    CourseTracking --> CourseRules
    CourseTracking --> "*" Evaluation
    CourseTracking --> "*" AttendanceRecord
    StudyLog --> Subject : subjectId
    StudySession --> Subject : subjectId (guía semanal)
    CourseStatusCalculator ..> CourseTracking : evaluate()
    PomodoroEngine ..> PomodoroSettings
```
