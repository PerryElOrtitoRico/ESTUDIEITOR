package com.planificador.ui;

import com.formdev.flatlaf.ui.FlatLineBorder;
import com.francos.ui.MarcaEstado;
import com.francos.ui.TemaFrancOS;

import com.planificador.model.StudySession;
import com.planificador.model.Subject;
import com.planificador.service.DataManager;
import com.planificador.service.ImportadorPlan;
import com.planificador.service.LectorIcs;
import com.planificador.service.PlanEstudio;
import com.planificador.service.StudyTimeStats;

import javax.swing.*;
import java.awt.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** El plan de estudio por fecha, visto de a una semana (siete columnas) o de a un mes (calendario). */
public class WeeklyPanel extends JPanel {
    private final MainWindow mainFrame;
    private JPanel contenido;
    private JLabel periodo;
    private JToggleButton verSemana;
    private JToggleButton verMes;

    /** Día de referencia: la semana y el mes que se muestran son los que lo contienen. */
    private LocalDate dia = LocalDate.now();

    private static final String[] DAYS_LABELS = {"Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo"};
    private static final Locale ES = Locale.forLanguageTag("es");
    private static final DateTimeFormatter DIA_MES = DateTimeFormatter.ofPattern("d/M");
    private static final DateTimeFormatter MES_ANIO = DateTimeFormatter.ofPattern("MMMM yyyy", ES);

    public WeeklyPanel() {
        this(null);
    }

    public WeeklyPanel(MainWindow mainFrame) {
        this.mainFrame = mainFrame;
        setLayout(new BorderLayout(15, 15));
        setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        initUI();
    }

    private void initUI() {
        verSemana = new JToggleButton("Semana", true);
        verMes = new JToggleButton("Mes");
        ButtonGroup grupo = new ButtonGroup();
        grupo.add(verSemana);
        grupo.add(verMes);
        verSemana.addActionListener(e -> refresh());
        verMes.addActionListener(e -> refresh());

        JButton anterior = new JButton("◀");
        anterior.setToolTipText("Anterior");
        anterior.addActionListener(e -> mover(-1));
        JButton siguiente = new JButton("▶");
        siguiente.setToolTipText("Siguiente");
        siguiente.addActionListener(e -> mover(1));
        JButton hoy = new JButton("Hoy");
        hoy.addActionListener(e -> {
            dia = LocalDate.now();
            refresh();
        });
        periodo = new JLabel();
        periodo.setFont(TemaFrancOS.letra(14f, Font.BOLD));

        JPanel navegacion = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        navegacion.add(verSemana);
        navegacion.add(verMes);
        navegacion.add(Box.createHorizontalStrut(10));
        navegacion.add(anterior);
        navegacion.add(hoy);
        navegacion.add(siguiente);
        navegacion.add(periodo);

        JButton importar = new JButton("Importar plan (.ics)");
        importar.addActionListener(e -> importar());
        // «Agregar estudio» está en la barra de herramientas de la ventana.
        JPanel fila = new JPanel(new BorderLayout());
        fila.add(navegacion, BorderLayout.WEST);
        fila.add(importar, BorderLayout.EAST);
        add(fila, BorderLayout.NORTH);

        contenido = new JPanel(new BorderLayout());
        add(contenido, BorderLayout.CENTER);
        refresh();
    }

    /** La acción principal (botón de la barra de herramientas): agrega una sesión el día elegido. */
    void agregar() {
        agregarSesion(this, dia, this::refrescarTodo);
    }

    private void mover(int paso) {
        dia = verMes.isSelected() ? dia.plusMonths(paso) : dia.plusWeeks(paso);
        refresh();
    }

    private void refrescarTodo() {
        if (mainFrame != null) mainFrame.refreshAllPanels();
        else refresh();
    }

    public void refresh() {
        contenido.removeAll();
        if (verMes.isSelected()) mostrarMes();
        else mostrarSemana();
        contenido.revalidate();
        contenido.repaint();
    }

    // ---- semana ----

    private void mostrarSemana() {
        LocalDate lunes = StudyTimeStats.weekStart(dia);
        periodo.setText("Semana del " + lunes.format(DIA_MES) + " al " + lunes.plusDays(6).format(DIA_MES));
        List<StudySession> plan = DataManager.getInstance().getStudySessions();

        JPanel grilla = new AnchoDeLaVista(new GridLayout(1, 7, 8, 8));
        for (int i = 0; i < 7; i++) {
            LocalDate fecha = lunes.plusDays(i);
            List<StudySession> delDia = PlanEstudio.delDia(plan, fecha);

            JPanel columna = new JPanel(new BorderLayout(5, 5));
            boolean esHoy = fecha.equals(LocalDate.now());
            columna.setBorder(esHoy ? new FlatLineBorder(new Insets(10, 6, 10, 6), TemaFrancOS.acento().vivo(), 2f, 10)
                    : Estilo.tarjeta(10, 6));

            JLabel etiqueta = new JLabel("<html><b>" + DAYS_LABELS[i] + " " + fecha.format(DIA_MES)
                    + "</b><br><font color='" + Estilo.gris() + "' size='2'>" + PlanEstudio.minutos(delDia) + " min planificados</font></html>");
            JButton mas = new JButton("+");
            mas.setToolTipText("Agregar sesión el " + DAYS_LABELS[i].toLowerCase(ES));
            mas.setMargin(new Insets(2, 6, 2, 6));
            mas.addActionListener(e -> agregarSesion(this, fecha, this::refrescarTodo));
            JPanel cabecera = new JPanel(new BorderLayout());
            cabecera.setOpaque(false);
            cabecera.add(etiqueta, BorderLayout.WEST);
            cabecera.add(mas, BorderLayout.EAST);
            columna.add(cabecera, BorderLayout.NORTH);

            JScrollPane scroll = new JScrollPane(listaDeSesiones(delDia, true));
            scroll.setBorder(null);
            scroll.setOpaque(false);
            scroll.getViewport().setOpaque(false);
            columna.add(scroll, BorderLayout.CENTER);
            grilla.add(columna);
        }
        JScrollPane scroll = new JScrollPane(grilla);
        scroll.setBorder(null);
        contenido.add(scroll, BorderLayout.CENTER);
    }

    /** Las tarjetas de las sesiones de un día. {@code angosto}: los botones van abajo (columnas de la semana). */
    private JPanel listaDeSesiones(List<StudySession> sesiones, boolean angosto) {
        JPanel lista = new AnchoDeLaVista(null);
        lista.setLayout(new BoxLayout(lista, BoxLayout.Y_AXIS));
        lista.setOpaque(false);
        if (sesiones.isEmpty()) {
            JLabel vacio = new JLabel("Sin sesiones");
            vacio.setForeground(Estilo.secundario());
            vacio.setBorder(BorderFactory.createEmptyBorder(15, 5, 5, 5));
            lista.add(vacio);
            return lista;
        }
        for (StudySession s : sesiones) {
            JPanel card = new JPanel(new BorderLayout(5, 5));
            card.setAlignmentX(Component.LEFT_ALIGNMENT);
            card.setBorder(Estilo.tarjeta(6, 4));

            JCheckBox chk = Estilo.casilla(new JCheckBox(textoSesion(s, angosto)));
            chk.setSelected(s.isCompleted());
            chk.setOpaque(false);
            chk.setVerticalTextPosition(SwingConstants.TOP);
            chk.addActionListener(e -> {
                DataManager.getInstance().setSessionCompleted(s, chk.isSelected());
                refrescarTodo();
            });

            JButton timerBtn = new JButton("▶");
            timerBtn.setToolTipText("Iniciar cronómetro");
            timerBtn.setMargin(new Insets(1, 4, 1, 4));
            timerBtn.addActionListener(e -> new TimerDialog(mainFrame, s.getDurationMinutes(), s.getSubjectId(),
                    s.getTopicDescription(), s.getId()).setVisible(true));
            JButton editBtn = new JButton("Editar");
            editBtn.setToolTipText("Editar o mover a otra fecha");
            editBtn.setMargin(new Insets(1, 4, 1, 4));
            editBtn.addActionListener(e -> editarSesion(this, s, this::refrescarTodo));
            JButton delBtn = new JButton("Borrar");
            delBtn.setMargin(new Insets(1, 4, 1, 4));
            delBtn.addActionListener(e -> borrarSesion(this, s, this::refrescarTodo));

            // Sin el ancho mínimo de 72 px de FlatLaf: así entran las siete columnas en 1280 px.
            for (JButton b : new JButton[]{timerBtn, editBtn, delBtn}) {
                b.putClientProperty("JComponent.minimumWidth", 0);
                if (angosto) b.setFont(TemaFrancOS.letra(11f, Font.PLAIN));
            }
            JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 2, 0));
            botones.setOpaque(false);
            botones.add(timerBtn);
            botones.add(editBtn);
            botones.add(delBtn);

            card.add(chk, BorderLayout.CENTER);
            card.add(botones, angosto ? BorderLayout.SOUTH : BorderLayout.EAST);
            card.setMaximumSize(new Dimension(Integer.MAX_VALUE, card.getPreferredSize().height + 40));
            lista.add(card);
            lista.add(Box.createRigidArea(new Dimension(0, 8)));
        }
        return lista;
    }

    /** Texto de una sesión para su casilla: hora, materia, tema, minutos y resultado esperado. */
    static String textoSesion(StudySession s, boolean angosto) {
        Subject sub = DataManager.getInstance().getSubjectById(s.getSubjectId());
        String hora = s.getStartTime() == null ? "" : s.getStartTime() + (angosto ? "<br>" : " · ");
        String resultado = s.getExpectedResult() == null || s.getExpectedResult().isBlank() ? ""
                : "<br><font color='" + Estilo.gris() + "'>Resultado: " + html(s.getExpectedResult()) + "</font>";
        return "<html>" + (angosto ? "<body style='width: 72px'>" : "") + hora + "<b>"
                + html(sub != null ? sub.getName() : "General") + "</b>" + (angosto ? "<br>" : " - ")
                + html(s.getTopicDescription()) + " <font color='" + Estilo.gris() + "'>(" + s.getDurationMinutes() + " min)</font>"
                + resultado + "</html>";
    }

    private static String html(String t) {
        return t == null ? "" : t.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    // ---- mes ----

    private void mostrarMes() {
        YearMonth mes = YearMonth.from(dia);
        String nombre = mes.format(MES_ANIO);
        periodo.setText(nombre.substring(0, 1).toUpperCase(ES) + nombre.substring(1));
        List<StudySession> plan = DataManager.getInstance().getStudySessions();

        JPanel grilla = new JPanel(new GridLayout(0, 7, 4, 4));
        for (String d : DAYS_LABELS) {
            JLabel l = new JLabel(d.substring(0, 3), SwingConstants.CENTER);
            l.setForeground(Estilo.secundario());
            grilla.add(l);
        }
        LocalDate primero = mes.atDay(1);
        for (int i = 1; i < primero.getDayOfWeek().getValue(); i++) grilla.add(new JLabel());
        for (int n = 1; n <= mes.lengthOfMonth(); n++) {
            LocalDate fecha = mes.atDay(n);
            List<StudySession> delDia = PlanEstudio.delDia(plan, fecha);
            long hechas = delDia.stream().filter(StudySession::isCompleted).count();
            String detalle = delDia.isEmpty() ? "&nbsp;"
                    : delDia.size() + " ses. · " + PlanEstudio.minutos(delDia) + " min"
                      + (hechas > 0 ? "<br>" + hechas + " hecha" + (hechas == 1 ? "" : "s") : "");
            JButton celda = new JButton("<html><center><b>" + n + "</b><br><font size='2'>" + detalle + "</font></center></html>");
            celda.setFocusPainted(false);
            boolean elegido = fecha.equals(dia);
            boolean esHoy = fecha.equals(LocalDate.now());
            // Elegido: fondo de selección; hoy: borde del acento; todo hecho: tilde (forma, no solo color).
            if (elegido) celda.putClientProperty("FlatLaf.style", "background:$List.selectionBackground; foreground:$List.selectionForeground");
            if (esHoy) celda.setBorder(new FlatLineBorder(new Insets(2, 2, 2, 2), TemaFrancOS.acento().vivo(), 2f, 8));
            if (!delDia.isEmpty() && hechas == delDia.size()) celda.setIcon(MarcaEstado.icono(MarcaEstado.Estado.HECHO));
            celda.getAccessibleContext().setAccessibleName(fecha + ": " + delDia.size() + " sesiones");
            celda.addActionListener(e -> {
                dia = fecha;
                refresh();
            });
            grilla.add(celda);
        }

        List<StudySession> delElegido = PlanEstudio.delDia(plan, dia);
        JLabel titulo = new JLabel(DAYS_LABELS[dia.getDayOfWeek().getValue() - 1] + " " + dia.format(DIA_MES) + " · "
                + PlanEstudio.minutos(delElegido) + " min planificados");
        titulo.setFont(TemaFrancOS.letra(14f, Font.BOLD));
        JScrollPane lista = new JScrollPane(listaDeSesiones(delElegido, false));
        lista.setBorder(null);
        JPanel detalle = new JPanel(new BorderLayout(0, 8));
        detalle.setBorder(BorderFactory.createEmptyBorder(12, 0, 0, 0));
        detalle.add(titulo, BorderLayout.NORTH);
        detalle.add(lista, BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, grilla, detalle);
        split.setResizeWeight(0.6);
        split.setBorder(null);
        contenido.add(split, BorderLayout.CENTER);
    }

    // ---- importar ----

    private void importar() {
        Path porDefecto = Path.of(System.getProperty("user.home"), ".local", "share", "planificador-semanal",
                "estructura-semanal.ics");
        JFileChooser selector = new JFileChooser(porDefecto.getParent().toFile());
        selector.setDialogTitle("Importar plan (.ics)");
        selector.setSelectedFile(porDefecto.toFile());
        if (selector.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;

        DataManager dm = DataManager.getInstance();
        ImportadorPlan.Cambios c;
        try {
            String texto = new String(Files.readAllBytes(selector.getSelectedFile().toPath()), StandardCharsets.UTF_8);
            dm.recargar(); // lo que haya traído Syncthing, antes de decidir qué se reemplaza
            c = ImportadorPlan.planear(LectorIcs.leer(texto, ZoneId.systemDefault()), dm.getSubjects(),
                    dm.getStudySessions(), dm.getStudyLogs(), dm.getImportantDates(), LocalDate.now(),
                    () -> UUID.randomUUID().toString());
        } catch (IOException | RuntimeException e) {
            JOptionPane.showMessageDialog(this, "No se pudo leer el archivo:\n" + e.getMessage(), "Importar plan",
                    JOptionPane.ERROR_MESSAGE);
            return;
        }
        if (c.vacio()) {
            JOptionPane.showMessageDialog(this, "El archivo no trae nada nuevo de hoy en adelante.", "Importar plan",
                    JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        Object[] opciones = {"Importar", "Cancelar"};
        int r = JOptionPane.showOptionDialog(this, resumen(c), "Importar plan", JOptionPane.DEFAULT_OPTION,
                JOptionPane.QUESTION_MESSAGE, null, opciones, opciones[0]);
        if (r != 0) return;
        dm.aplicarImportacion(c);
        if (!c.agregar().isEmpty()) dia = LocalDate.parse(c.agregar().get(0).getDate());
        refrescarTodo();
    }

    /** Lo que va a pasar al importar, en castellano. */
    static String resumen(ImportadorPlan.Cambios c) {
        StringBuilder sb = new StringBuilder("De hoy en adelante:\n");
        sb.append("• Sesiones que se agregan: ").append(c.agregar().size())
                .append(" (").append(StudyTimeStats.formatMinutes(PlanEstudio.minutos(c.agregar()))).append(")\n");
        sb.append("• Sesiones pendientes que se reemplazan: ").append(c.quitar().size()).append("\n");
        if (!c.materiasNuevas().isEmpty()) {
            sb.append("• Materias que se crean: ")
                    .append(String.join(", ", c.materiasNuevas().stream().map(Subject::getName).toList())).append("\n");
        }
        if (!c.fechasNuevas().isEmpty()) {
            sb.append("• Fechas clave que se suman: ").append(String.join(", ", c.fechasNuevas().stream()
                    .map(f -> f.getTitle() + " (" + f.getDate() + ")").toList())).append("\n");
        }
        for (String aviso : c.avisos()) sb.append("⚠ ").append(aviso).append("\n");
        sb.append("\nLas sesiones hechas, las cronometradas y las cargadas a mano no se tocan.");
        return sb.toString();
    }

    // ---- agregar, editar y borrar (los usan Hoy y este panel) ----

    /** Pide confirmación y borra la sesión; después corre {@code despues}. */
    static void borrarSesion(Component parent, StudySession s, Runnable despues) {
        int confirm = JOptionPane.showConfirmDialog(parent, "¿Eliminar la sesión: " + s.getTopicDescription() + "?", "Eliminar Sesión", JOptionPane.YES_NO_OPTION);
        if (confirm == JOptionPane.YES_OPTION) {
            DataManager.getInstance().removeStudySession(s.getId());
            despues.run();
        }
    }

    /** Diálogo para agregar una sesión en esa fecha (se puede cambiar); si se acepta, guarda y corre {@code despues}. */
    static void agregarSesion(Component parent, LocalDate fecha, Runnable despues) {
        dialogoSesion(parent, null, fecha, despues);
    }

    /** Diálogo para editar la sesión (cambiar la fecha la mueve); si se acepta, guarda y corre {@code despues}. */
    static void editarSesion(Component parent, StudySession session, Runnable despues) {
        dialogoSesion(parent, session, session.fecha() != null ? session.fecha() : LocalDate.now(), despues);
    }

    private static void dialogoSesion(Component parent, StudySession session, LocalDate fecha, Runnable despues) {
        DataManager dm = DataManager.getInstance();
        List<Subject> subjects = dm.getSubjects();
        JComboBox<String> subCombo = new JComboBox<>(subjects.isEmpty() ? new String[]{"General"}
                : subjects.stream().map(Subject::getName).toArray(String[]::new));
        JTextField fechaField = new JTextField(fecha.toString());
        JTextField horaField = new JTextField(session != null && session.getStartTime() != null ? session.getStartTime() : "");
        JTextField topicField = new JTextField(session != null ? session.getTopicDescription() : "");
        JTextField durationField = new JTextField(session != null ? String.valueOf(session.getDurationMinutes()) : "60");
        JTextField resultadoField = new JTextField(session != null && session.getExpectedResult() != null ? session.getExpectedResult() : "", 30);
        if (session != null) {
            for (int i = 0; i < subjects.size(); i++) {
                if (subjects.get(i).getId().equals(session.getSubjectId())) subCombo.setSelectedIndex(i);
            }
        }
        Object[] message = {
                "Fecha (AAAA-MM-DD):", fechaField,
                "Hora (HH:mm, opcional):", horaField,
                "Materia:", subCombo,
                "Tema / Actividad de estudio:", topicField,
                "Duración en minutos:", durationField,
                "Resultado esperado (opcional):", resultadoField
        };
        String titulo = session == null ? "Agregar Estudio al plan" : "Editar Sesión de Estudio";
        while (true) {
            if (JOptionPane.showConfirmDialog(parent, message, titulo, JOptionPane.OK_CANCEL_OPTION,
                    JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
            String error = null;
            LocalDate nuevaFecha = null;
            int minutos = 0;
            String hora = horaField.getText().trim();
            String topic = topicField.getText().trim();
            try {
                nuevaFecha = LocalDate.parse(fechaField.getText().trim());
            } catch (DateTimeParseException e) {
                error = "La fecha tiene que ser AAAA-MM-DD, por ejemplo " + LocalDate.now() + ".";
            }
            try {
                minutos = Integer.parseInt(durationField.getText().trim());
            } catch (NumberFormatException e) {
                minutos = 0;
            }
            if (error == null && !hora.isEmpty() && !PlanEstudio.horaValida(hora)) error = "La hora tiene que ser HH:mm, por ejemplo 09:30.";
            if (error == null && topic.isEmpty()) error = "El tema de estudio no puede estar vacío.";
            if (error == null && (minutos < 1 || minutos > 1440)) error = "La duración tiene que ser un número de minutos entre 1 y 1440.";
            if (error != null) {
                JOptionPane.showMessageDialog(parent, error, "Revisá los datos", JOptionPane.WARNING_MESSAGE);
                continue;
            }
            String subId = subjects.isEmpty() || subCombo.getSelectedIndex() >= subjects.size() ? "general"
                    : subjects.get(subCombo.getSelectedIndex()).getId();
            String resultado = resultadoField.getText().trim().isEmpty() ? null : resultadoField.getText().trim();
            if (session == null) {
                dm.addStudySession(new StudySession("ss_" + UUID.randomUUID(), nuevaFecha.toString(),
                        hora.isEmpty() ? null : hora, subId, topic, minutos, resultado, StudySession.ORIGEN_MANUAL));
            } else {
                session.setStartTime(hora.isEmpty() ? null : hora);
                session.setSubjectId(subId);
                session.setTopicDescription(topic);
                session.setDurationMinutes(minutos);
                session.setExpectedResult(resultado);
                if (nuevaFecha.equals(session.fecha())) dm.saveData();
                else dm.moverSesion(session, nuevaFecha);
            }
            despues.run();
            return;
        }
    }

    /** Grilla que ocupa el ancho visible: las siete columnas se reparten la ventana en vez de pedir scroll lateral. */
    private static final class AnchoDeLaVista extends JPanel implements Scrollable {
        AnchoDeLaVista(LayoutManager layout) { super(layout); }
        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 16; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return r.height; }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return getParent() != null && getParent().getHeight() > getPreferredSize().height; }
    }
}
