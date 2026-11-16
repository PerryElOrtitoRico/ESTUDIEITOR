package com.planificador.ui;

import com.planificador.model.StudySession;
import com.planificador.model.Subject;
import com.planificador.service.DataManager;
import com.planificador.service.PlanEstudio;

import javax.swing.*;
import java.awt.*;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

public class TodayPanel extends JPanel {
    private MainWindow mainFrame;
    private JPanel sessionsListPanel;
    private JLabel headerLabel;
    private CountdownPanel countdownPanel;

    public TodayPanel() {
        this(null);
    }

    public TodayPanel(MainWindow mainFrame) {
        this.mainFrame = mainFrame;
        setLayout(new BorderLayout(15, 15));
        setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        initUI();
    }

    private void initUI() {
        JPanel topHeader = new JPanel(new BorderLayout());
        headerLabel = new JLabel("Plan de Estudio de Hoy");
        headerLabel.setFont(new Font("SansSerif", Font.BOLD, 22));

        JPanel rightBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));

        JButton addTodayBtn = new JButton("Agregar Estudio Hoy");
        addTodayBtn.setFocusPainted(false);
        addTodayBtn.addActionListener(e -> showAddTodaySessionDialog());

        JButton timerBtn = new JButton("⏱Cronómetro");
        timerBtn.setFocusPainted(false);
        timerBtn.addActionListener(e -> {
            TimerDialog dialog = new TimerDialog(mainFrame, 25);
            dialog.setVisible(true);
        });

        JButton pomodoroBtn = new JButton("Pomodoro");
        pomodoroBtn.setFocusPainted(false);
        pomodoroBtn.addActionListener(e -> PomodoroDialog.mostrar(mainFrame));

        rightBtns.add(addTodayBtn);
        rightBtns.add(pomodoroBtn);
        rightBtns.add(timerBtn);

        topHeader.add(headerLabel, BorderLayout.WEST);
        topHeader.add(rightBtns, BorderLayout.EAST);

        // Cuenta regresiva de las fechas importantes, debajo del título
        countdownPanel = new CountdownPanel();
        JPanel north = new JPanel(new BorderLayout(0, 6));
        north.add(topHeader, BorderLayout.NORTH);
        north.add(countdownPanel, BorderLayout.CENTER);
        add(north, BorderLayout.NORTH);

        sessionsListPanel = new JPanel();
        sessionsListPanel.setLayout(new BoxLayout(sessionsListPanel, BoxLayout.Y_AXIS));
        JScrollPane scrollPane = new JScrollPane(sessionsListPanel);
        scrollPane.setBorder(null);

        add(scrollPane, BorderLayout.CENTER);

        refresh();
    }

    static String getTodayDayKey() {
        DayOfWeek dow = LocalDate.now().getDayOfWeek();
        return switch (dow) {
            case MONDAY -> "lunes";
            case TUESDAY -> "martes";
            case WEDNESDAY -> "miercoles";
            case THURSDAY -> "jueves";
            case FRIDAY -> "viernes";
            case SATURDAY -> "sabado";
            case SUNDAY -> "domingo";
        };
    }

    public void refresh() {
        if (countdownPanel != null) countdownPanel.refresh();
        sessionsListPanel.removeAll();

        String todayName = getTodayDayKey();

        // Lo planeado para la fecha de hoy, por hora.
        List<StudySession> todaySessions = PlanEstudio.delDia(DataManager.getInstance().getStudySessions(), LocalDate.now());

        if (todaySessions.isEmpty()) {
            JPanel emptyBox = new JPanel();
            emptyBox.add(new JLabel("¡No tienes sesiones programadas para hoy (" + todayName + ")! Presiona 'Agregar Estudio Hoy' para agregar una."));
            sessionsListPanel.add(emptyBox);
        } else {
            for (StudySession session : todaySessions) {
                Subject sub = DataManager.getInstance().getSubjectById(session.getSubjectId());
                String subName = sub != null ? sub.getName() : "General";

                JPanel card = new JPanel(new BorderLayout(10, 10));

                card.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(session.isCompleted() ? new Color(0x43A047) : UIManager.getColor("Component.borderColor"), 1),
                        BorderFactory.createEmptyBorder(10, 15, 10, 15)
                ));

                JCheckBox chk = new JCheckBox(WeeklyPanel.textoSesion(session, false));
                chk.setSelected(session.isCompleted());
                chk.setOpaque(false);
                chk.addActionListener(e -> {
                    DataManager.getInstance().setSessionCompleted(session, chk.isSelected());
                    if (mainFrame != null) mainFrame.refreshAllPanels();
                    else refresh();
                });

                JButton startBtn = new JButton("▶ Iniciar Cronómetro");
                startBtn.addActionListener(e -> {
                    TimerDialog dialog = new TimerDialog(mainFrame, session.getDurationMinutes(), session.getSubjectId(), session.getTopicDescription(), session.getId());
                    dialog.setVisible(true);
                });

                Runnable despues = () -> {
                    if (mainFrame != null) mainFrame.refreshAllPanels();
                    else refresh();
                };
                JButton editBtn = new JButton("Editar");
                editBtn.addActionListener(e -> WeeklyPanel.editarSesion(this, session, despues));
                JButton delBtn = new JButton("Borrar");
                delBtn.addActionListener(e -> WeeklyPanel.borrarSesion(this, session, despues));

                JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
                botones.setOpaque(false);
                botones.add(startBtn);
                botones.add(editBtn);
                botones.add(delBtn);

                card.add(chk, BorderLayout.CENTER);
                card.add(botones, BorderLayout.EAST);
                card.setMaximumSize(new Dimension(Integer.MAX_VALUE, card.getPreferredSize().height + 10));
                sessionsListPanel.add(card);
                sessionsListPanel.add(Box.createRigidArea(new Dimension(0, 10)));
            }
        }

        sessionsListPanel.revalidate();
        sessionsListPanel.repaint();
    }

    private void showAddTodaySessionDialog() {
        WeeklyPanel.agregarSesion(this, LocalDate.now(), () -> {
            if (mainFrame != null) mainFrame.refreshAllPanels();
            else refresh();
        });
    }
}
