package com.planificador.ui;

import com.francos.ui.TemaFrancOS;

import com.planificador.model.PomodoroSettings;
import com.planificador.model.StudyLog;
import com.planificador.model.StudySession;
import com.planificador.model.Subject;
import com.planificador.model.Topic;
import com.planificador.model.Unit;
import com.planificador.service.CronometroSesion;
import com.planificador.service.DataManager;
import com.planificador.service.PomodoroEngine;
import com.planificador.service.PomodoroPhase;
import com.planificador.service.StudyLogFactory;

import javax.swing.*;
import java.awt.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Pomodoro: elijo materia (y tema, opcional) y corre ciclos de estudio y descanso.
 * Cada ciclo de estudio terminado se guarda como StudyLog. Al terminar cada fase el reloj se detiene y suena un aviso.
 */
public class PomodoroPanel extends JPanel {

    private final Runnable onSaved;               // se llama después de guardar un ciclo (para refrescar otras pantallas)
    final JComboBox<String> subjectCombo = new JComboBox<>();
    final JComboBox<String> topicCombo = new JComboBox<>();
    final JComboBox<String> sessionCombo = new JComboBox<>();
    final JLabel sessionLabel = new JLabel(" ", SwingConstants.CENTER);
    final JLabel timeLabel = new JLabel("25:00", SwingConstants.CENTER);
    final JLabel phaseLabel = new JLabel("Estudio", SwingConstants.CENTER);
    final JLabel cyclesLabel = new JLabel("Ciclos completos: 0", SwingConstants.CENTER);
    final JTextField noteField = new JTextField();   // nota opcional que se guarda con el próximo ciclo de estudio
    final JButton startButton = new JButton("▶ Iniciar");
    final JButton skipButton = new JButton("⏭ Saltear");
    final JButton settingsButton = new JButton("Ajustes");
    private final Timer timer = new Timer(1000, e -> onTick());

    private List<Subject> subjects = new ArrayList<>();
    private List<Topic> topics = new ArrayList<>();   // temas de la materia elegida, en el orden del combo (índice 0 = sin tema)
    PomodoroEngine engine;
    boolean running = false;
    private Subject cycleSubject;                 // materia y tema con que arrancó el ciclo de estudio en curso
    private Topic cycleTopic;
    private String cycleDesc;                     // descripción de la sesión ligada con que arrancó el ciclo (o null)
    private List<StudySession> sessions = new ArrayList<>();   // sesiones de hoy, en el orden del combo (índice 0 = ninguna)
    private CronometroSesion cron;                // reloj de la sesión ligada: corre en las fases de estudio y para en los descansos
    private long lastTickNanos = System.nanoTime();
    private Consumer<String> alActualizar;        // recibe "fase mm:ss" cada vez que cambian las etiquetas (reloj flotante)

    public PomodoroPanel(Runnable onSaved) {
        this.onSaved = onSaved;
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));

        JPanel choose = new JPanel(new GridLayout(4, 2, 8, 6));
        choose.add(new JLabel("Sesión de hoy (opcional):"));
        choose.add(sessionCombo);
        choose.add(new JLabel("Materia:"));
        choose.add(subjectCombo);
        choose.add(new JLabel("Tema (opcional):"));
        choose.add(topicCombo);
        choose.add(new JLabel("Nota de la sesión (opcional):"));
        choose.add(noteField);
        add(choose, BorderLayout.NORTH);

        timeLabel.setFont(TemaFrancOS.letra(56f, Font.BOLD));
        phaseLabel.setFont(TemaFrancOS.letra(16f, Font.BOLD));
        JPanel center = new JPanel(new GridLayout(4, 1));
        center.add(phaseLabel);
        center.add(timeLabel);
        center.add(sessionLabel);
        center.add(cyclesLabel);
        add(center, BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout());
        buttons.add(startButton);
        buttons.add(skipButton);
        buttons.add(settingsButton);
        add(buttons, BorderLayout.SOUTH);

        startButton.addActionListener(e -> toggle());
        skipButton.addActionListener(e -> skipPhase());
        settingsButton.addActionListener(e -> editSettings());
        subjectCombo.addActionListener(e -> loadTopics());
        sessionCombo.addActionListener(e -> sessionChosen());

        loadSubjects();
        engine = new PomodoroEngine(DataManager.getInstance().getPomodoroSettings());
        cargarSesiones(java.time.LocalDate.now());
        updateLabels();
    }

    /** Llena el combo de materias con DataManager.getInstance().getSubjects(). */
    private void loadSubjects() {
        subjects = new ArrayList<>(DataManager.getInstance().getSubjects());
        subjectCombo.removeAllItems();
        for (Subject s : subjects) subjectCombo.addItem(s.getName());
        loadTopics();
    }

    /** Llena el combo con las sesiones del plan de esa fecha. Sin elegir ninguna no se liga nada. */
    void cargarSesiones(java.time.LocalDate fecha) {
        sessions = new ArrayList<>();
        sessionCombo.removeAllItems();
        sessionCombo.addItem("(ninguna)");
        for (StudySession ss : com.planificador.service.PlanEstudio.delDia(DataManager.getInstance().getStudySessions(), fecha)) {
            Subject sub = DataManager.getInstance().getSubjectById(ss.getSubjectId());
            sessions.add(ss);
            sessionCombo.addItem((sub != null ? sub.getName() : "General") + " - " + ss.getTopicDescription()
                    + " (" + ss.getDurationMinutes() + " min)");
        }
    }

    /** La sesión ligada, o null si está elegido "(ninguna)". */
    StudySession selectedSession() {
        int i = sessionCombo.getSelectedIndex() - 1;
        return (i >= 0 && i < sessions.size()) ? sessions.get(i) : null;
    }

    /** Al elegir una sesión: arranca su reloj y se alinea la materia; "(ninguna)" lo apaga. */
    private void sessionChosen() {
        StudySession ss = selectedSession();
        cron = ss != null ? new CronometroSesion(ss.getDurationMinutes()) : null;
        if (ss != null) {
            for (int i = 0; i < subjects.size(); i++) {
                if (subjects.get(i).getId().equals(ss.getSubjectId())) { subjectCombo.setSelectedIndex(i); break; }
            }
        }
        updateLabels();
    }

    /** Llena el combo de temas con "(sin tema)" y los temas de todas las unidades de la materia elegida. */
    private void loadTopics() {
        topics = new ArrayList<>();
        topicCombo.removeAllItems();
        topicCombo.addItem("(sin tema)");
        Subject s = selectedSubject();
        if (s == null || s.getUnits() == null) return;
        for (Unit u : s.getUnits()) {
            for (Topic t : u.getTopics()) {
                topics.add(t);
                topicCombo.addItem(t.getTitle());
            }
        }
    }

    Subject selectedSubject() {
        int i = subjectCombo.getSelectedIndex();
        return (i >= 0 && i < subjects.size()) ? subjects.get(i) : null;
    }

    /** El tema elegido, o null si está elegido "(sin tema)". */
    Topic selectedTopic() {
        int i = topicCombo.getSelectedIndex() - 1;
        return (i >= 0 && i < topics.size()) ? topics.get(i) : null;
    }

    /** Un segundo del reloj (lo llama el Timer). */
    void onTick() {
        // Se cuenta contra el reloj del sistema: si el equipo se suspendió o la interfaz se trabó, no se pierde tiempo.
        long now = System.nanoTime();
        int n = (int) Math.max(1, Math.min(3600, Math.round((now - lastTickNanos) / 1e9)));
        lastTickNanos += n * 1_000_000_000L;
        PomodoroPhase finished = null;
        for (int i = 0; i < n && finished == null; i++) {
            if (cron != null && engine.phase() == PomodoroPhase.WORK) cron.avanzar(1);   // el reloj de la sesión solo corre estudiando
            finished = engine.tick();
        }
        if (finished == PomodoroPhase.WORK) saveCycle();
        if (finished != null) cycleSubject = null;
        updateLabels();
        if (finished != null) {
            timer.stop();
            running = false;
            startButton.setText("▶ Seguir");
            sessionCombo.setEnabled(true);
            subjectCombo.setEnabled(selectedSession() == null);
            topicCombo.setEnabled(selectedSession() == null);
            Toolkit.getDefaultToolkit().beep();
        }
    }

    /** Guarda el ciclo de estudio que acaba de terminar como StudyLog. */
    void saveCycle() {
        Subject s = cycleSubject != null ? cycleSubject : selectedSubject();
        if (s == null) return;
        Topic t = cycleSubject != null ? cycleTopic : selectedTopic();
        String titulo = t != null ? t.getTitle() : (cycleSubject != null ? cycleDesc : null);
        int minutes = engine.minutesFor(PomodoroPhase.WORK);
        StudyLog log = StudyLogFactory.fromWorkCycle("pl_" + java.util.UUID.randomUUID(), s.getId(), t != null ? t.getId() : null, titulo, java.time.LocalDateTime.now(), minutes);
        log.setNote(DataManager.limpiarNota(noteField.getText()));
        noteField.setText("");
        DataManager.getInstance().addStudyLog(log);
        if (onSaved != null) onSaved.run();
    }

    /** Pone en las etiquetas el tiempo, la fase y los ciclos del engine. */
    void updateLabels() {
        timeLabel.setText(PomodoroEngine.format(engine.secondsLeft()));
        phaseLabel.setText(phaseName(engine.phase()));
        cyclesLabel.setText("Ciclos completos: " + engine.completedWorkCycles());
        String sesion = cron == null ? null
                : cron.cumplida() ? "Sesión cumplida" : "Sesión: " + PomodoroEngine.format(cron.restantes());
        sessionLabel.setText(sesion != null ? sesion : " ");
        if (alActualizar != null) {
            alActualizar.accept(phaseLabel.getText() + "  " + timeLabel.getText() + (sesion != null ? "  |  " + sesion : ""));
        }
    }

    /** Avisa el texto del reloj en cada actualización; se llama una vez al registrar para mostrar el valor actual. */
    public void setAlActualizar(Consumer<String> alActualizar) {
        this.alActualizar = alActualizar;
        updateLabels();
    }

    /** Iniciar / pausar. */
    void toggle() {
        if (running) {
            timer.stop();
            running = false;
            startButton.setText("▶ Seguir");
            sessionCombo.setEnabled(engine.phase() != PomodoroPhase.WORK || cycleSubject == null);
        } else {
            if (selectedSubject() == null) {
                JOptionPane.showMessageDialog(this, "Primero agregá una materia.", "Pomodoro", JOptionPane.WARNING_MESSAGE);
                return;
            }
            if (engine.phase() == PomodoroPhase.WORK && cycleSubject == null) {
                cycleSubject = selectedSubject();
                cycleTopic = selectedSession() != null ? null : selectedTopic();
                cycleDesc = selectedSession() != null ? selectedSession().getTopicDescription() : null;
            }
            subjectCombo.setEnabled(cycleSubject == null && selectedSession() == null);
            topicCombo.setEnabled(cycleSubject == null && selectedSession() == null);
            sessionCombo.setEnabled(false);
            lastTickNanos = System.nanoTime();
            timer.start();
            running = true;
            startButton.setText("⏸ Pausar");
        }
    }

    /** Termina la fase actual sin guardarla. */
    void skipPhase() {
        engine.skip();
        cycleSubject = null;
        subjectCombo.setEnabled(selectedSession() == null);
        topicCombo.setEnabled(selectedSession() == null);
        sessionCombo.setEnabled(true);
        updateLabels();
    }

    /** Detiene el reloj (al cerrar la ventana). */
    public void stop() {
        timer.stop();
        running = false;
    }

    /** Diálogo para cambiar los minutos; se guardan en DataManager y valen desde el próximo ciclo de estudio. */
    private void editSettings() {
        PomodoroSettings actual = DataManager.getInstance().getPomodoroSettings();
        JSpinner work = new JSpinner(new SpinnerNumberModel(actual.getWorkMinutes(), 1, 180, 1));
        JSpinner shortBreak = new JSpinner(new SpinnerNumberModel(actual.getShortBreakMinutes(), 1, 60, 1));
        JSpinner longBreak = new JSpinner(new SpinnerNumberModel(actual.getLongBreakMinutes(), 1, 120, 1));
        JSpinner every = new JSpinner(new SpinnerNumberModel(actual.getCyclesBeforeLongBreak(), 1, 12, 1));
        Object[] campos = {"Minutos de estudio:", work, "Descanso corto (min):", shortBreak,
                "Descanso largo (min):", longBreak, "Descanso largo cada (ciclos):", every};
        int op = JOptionPane.showConfirmDialog(this, campos, "Ajustes del Pomodoro", JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE);
        if (op != JOptionPane.OK_OPTION) return;
        PomodoroSettings nuevos = new PomodoroSettings((Integer) work.getValue(), (Integer) shortBreak.getValue(),
                (Integer) longBreak.getValue(), (Integer) every.getValue());
        DataManager.getInstance().setPomodoroSettings(nuevos);
        if (!running && engine.completedWorkCycles() == 0 && engine.phase() == PomodoroPhase.WORK) {
            engine = new PomodoroEngine(nuevos);
        }
        updateLabels();
    }

    /** Nombre de la fase para mostrar. */
    static String phaseName(PomodoroPhase p) {
        return switch (p) {
            case WORK -> "Estudio";
            case SHORT_BREAK -> "Descanso corto";
            case LONG_BREAK -> "Descanso largo";
        };
    }
}
