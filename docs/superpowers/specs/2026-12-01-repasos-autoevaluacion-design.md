# Repasos con autoevaluación — diseño

Fecha: 2026-12-01. Estado: **borrador para que Franco apruebe**.

## Por qué

Lo que más mueve la nota es **recordar sin mirar** y **espaciar los repasos**. Franco decidió que la repetición espaciada la planifica la skill `planificador-semanal` (es la que arma qué estudiar cada día), y que ESTUDIEITOR hace lo que la skill no puede: **registrar cómo te fue en cada repaso** el día que lo hacés y dejárselo a la skill para que reprograme con eso (acercar lo que salió mal, espaciar lo que salió bien) sin preguntar tarea por tarea.

Hoy la skill solo repasa en la semana previa al examen y el `.ics` no dice qué tarea es un repaso ni cuál es en la skill, así que la app no puede devolverle nada.

## Reparto (decidido por Franco)

- **Skill** (fuera de este repo, tarea aparte): agenda repasos espaciados después de cada tema (+1, +3, +7 días, +14 si entra) además de la semana final; marca los repasos y el id de tarea en el `.ics`; al reprogramar lee los resultados de la carpeta de ESTUDIEITOR. Incluye cambiar `validar-plan.jar`, que hoy rechaza `REPASO` fuera de la última semana.
- **ESTUDIEITOR** (este diseño): lee esas marcas, pide la autoevaluación al marcar hecho un repaso, la guarda donde la skill la lee y la muestra.

## Objetivos

1. Importar del `.ics` si una sesión es **repaso** y el **id de la tarea** de la skill.
2. Al marcar hecha una sesión de **repaso** (PC y Android), pedir **Mal / Regular / Bien**. Solo repasos: los temas nuevos se marcan como hoy, sin pregunta (decisión de Franco).
3. Guardar el resultado en la misma sesión del plan (`plan/<id>.json`), que la skill lee directo.
4. Que se vea: los repasos distinguidos en Hoy y en la Guía, y en Progreso los repasos que salieron mal o regular.

## No objetivos

- La app **no** calcula intervalos ni agenda repasos: eso es de la skill.
- Sin LLM (decisión de Franco).
- No se manda nada nuevo al Panel.
- No se autoevalúan los temas nuevos ni los Pomodoros sueltos.
- Sin archivo de exportación aparte: la skill lee `plan/*.json`.

## Anti-objetivos

- Que marcar una sesión común se vuelva más lento (la pregunta aparece solo en repasos).
- Romper la importación de los `.ics` actuales: un `.ics` sin marcas se importa igual que hoy, todo como tema.
- Que reimportar borre una autoevaluación ya cargada.

## Formato en el `.ics` (contrato con la skill)

Cada viñeta del bloque `Estudio <Materia>` puede llevar dos marcas opcionales:

```
• [REPASO] Raices de ecuaciones (Practica cap. 11), 20 min {t42}
Resultado: Responder 8 preguntas sin mirar y marcar las que fallo
```

- `[REPASO]` al comienzo (después de `•`), sin importar mayúsculas: la sesión es un repaso. Sin la marca, es tema.
- `{<id>}` al final, después de `min`: id de la tarea en `plan.json` de la skill (letras, números, `-` y `_`). Puede faltar.
- Ninguna de las dos marcas queda dentro del texto del tema.
- *(Decisión mía)* Marcas mal formadas nunca hacen perder la sesión: un `{…}` con caracteres inválidos se descarta (sesión sin `taskId`); la viñeta se importa igual.

## Datos

Campos nuevos en `StudySession` (`plan/<id>.json`), todos opcionales; los archivos viejos se leen sin cambios:

| Campo | Qué es |
|---|---|
| `kind` | `"repaso"` o ausente (= tema) |
| `taskId` | id de la tarea de la skill; ausente si el `.ics` no lo trae o la sesión es manual |
| `rating` | `"mal"`, `"regular"`, `"bien"`; solo en repasos hechos y evaluados |

Ejemplo de lo que lee la skill:

```json
{"id":"…","date":"2026-12-03","startTime":"09:00","subjectId":"…","topicDescription":"Raices de ecuaciones (Practica cap. 11)",
 "durationMinutes":20,"completed":true,"origin":"ics","kind":"repaso","taskId":"t42","rating":"mal"}
```

Lo que la skill puede sacar de ahí: tarea hecha (`completed`), no hecha (pendiente con fecha pasada) y cómo salió (`rating`). Las sesiones pendientes se reemplazan al reimportar; las hechas (con su `rating`) se conservan, como hoy. *(Decisión mía)* Una sesión conservada no se modifica aunque el `.ics` nuevo traiga marcas para ella (no se le copian `kind` ni `taskId`): la reimportación sigue sin tocar lo conservado.

## Comportamiento

- **Marcar hecho un repaso**: aparece una ventanita "¿Cómo te fue con el repaso de <tema>?" con **Mal**, **Regular**, **Bien** y **Cancelar**. Elegir uno marca la sesión como hecha (igual que hoy: historial, sin duplicar si se cronometró) y guarda `rating`. **Cancelar** no marca nada.
- **Desmarcar** un repaso borra también su `rating`. Para cambiar la nota: desmarcar y volver a marcar.
- **Mover** de fecha un repaso hecho conserva su `rating`.
- El cronómetro y el Pomodoro **no** marcan la sesión como hecha (hoy tampoco): un repaso cronometrado se marca después con la casilla, y ahí se pide la nota. No hay diálogo dentro del Reloj.
- Repaso creado a mano: el formulario de sesión (PC y Android) tiene una casilla **Repaso**. *(Decisión mía)* Destildarla borra el `rating`; tildarla en una sesión ya hecha no pide nota (para evaluarla, desmarcar y volver a marcar).
- **Hoy y Guía**: los repasos se ven con el prefijo `🔁` en el texto de la sesión; hechos y evaluados, con el resultado al final (`· bien`).
- **Progreso** (PC y Android): sección **Repasos flojos** por materia: por cada tema (misma materia y tema, sin importar tildes ni mayúsculas) se toma su **último repaso evaluado**; aparece si ese último fue mal o regular y su fecha de sesión está en los últimos 30 días. Orden: del más reciente al más viejo (`Interpolación — mal, 28/11`, fecha de la sesión). Si después te salió bien, deja de aparecer. Si no hay ninguno, la sección no aparece. *(Decisión mía: no se guarda fecha de marcado.)*

## Restricciones

- La lógica nueva va en `model`/`service` (Java puro, se copia sola a Android con `copiarCompartido`) y lleva tests JUnit; la UI se prueba a mano.
- Sin dependencias nuevas.
- Mismo guardado que hoy: solo se escribe el archivo de la sesión que cambió.
- PC y Android a la vez: un campo que una versión no conoce se perdería al guardar desde ella (límite conocido del diseño del 8/11), así que se instalan las dos juntas.

## Lo que queda para quien construye

- Nombres de métodos y dónde vive el parseo de las marcas (probablemente `ImportadorPlan`).
- Cómo se ve exactamente la ventanita de autoevaluación en Swing y en Android, siguiendo lo que ya hay.
- Sección de Progreso: formato fino, siempre que respete lo de arriba.
