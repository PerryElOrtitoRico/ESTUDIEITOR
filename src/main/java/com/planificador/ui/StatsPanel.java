package com.planificador.ui;

import com.francos.ui.EstadoVacio;
import com.francos.ui.Recuadro;
import com.francos.ui.TemaFrancOS;

import com.planificador.model.StudySession;
import com.planificador.model.Subject;
import com.planificador.model.Topic;
import com.planificador.model.Unit;
import com.planificador.service.DataManager;

import javax.swing.*;
import java.awt.*;
import java.util.List;

public class StatsPanel extends JPanel {
    private MainWindow mainFrame;
    private JPanel statsContent;

    public StatsPanel() {
        this(null);
    }

    public StatsPanel(MainWindow mainFrame) {
        this.mainFrame = mainFrame;
        setLayout(new BorderLayout(15, 15));
        setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        initUI();
    }

    private void initUI() {
        statsContent = new JPanel();
        statsContent.setLayout(new BoxLayout(statsContent, BoxLayout.Y_AXIS));
        JScrollPane scrollPane = new JScrollPane(statsContent);
        scrollPane.setBorder(null);

        add(scrollPane, BorderLayout.CENTER);

        refresh();
    }

    public void refresh() {
        statsContent.removeAll();

        List<Subject> subjects = DataManager.getInstance().getSubjects();
        // El plan de esta semana (el plan es por fecha).
        List<StudySession> sessions = com.planificador.service.PlanEstudio.deLaSemana(
                DataManager.getInstance().getStudySessions(),
                com.planificador.service.StudyTimeStats.weekStart(java.time.LocalDate.now()));

        // Metric summary grid
        JPanel metricsGrid = new JPanel(new GridLayout(1, 4, 10, 10));

        int totalSessions = sessions.size();
        int completedSessions = (int) sessions.stream().filter(StudySession::isCompleted).count();
        int totalMinutesPlanned = sessions.stream().mapToInt(StudySession::getDurationMinutes).sum();
        int totalMinutesCompleted = sessions.stream().filter(StudySession::isCompleted).mapToInt(StudySession::getDurationMinutes).sum();

        int totalTopicsCount = 0;
        int completedTopicsCount = 0;
        for (Subject s : subjects) {
            for (Unit u : s.getUnits()) {
                for (Topic t : u.getTopics()) {
                    totalTopicsCount++;
                    if (t.isCompleted()) completedTopicsCount++;
                }
            }
        }
        int overallSyllabusPercent = totalTopicsCount > 0 ? (completedTopicsCount * 100 / totalTopicsCount) : 0;

        if (subjects.isEmpty()) {
            // Primer arranque: sin materias no hay nada que medir.
            statsContent.add(new EstadoVacio("Todavía no hay progreso para mostrar",
                    "Acá ves las horas planificadas y hechas de la semana y el avance de cada materia según los temas que tildes.",
                    mainFrame == null ? null : "Cargar materias", mainFrame == null ? null : () -> mainFrame.showCard("MATERIAS")));
            statsContent.revalidate();
            statsContent.repaint();
            return;
        }
        metricsGrid.add(createMetricCard("Planificado esta semana", String.format("%.1f", totalMinutesPlanned / 60.0), "h"));
        metricsGrid.add(createMetricCard("Hecho esta semana", String.format("%.1f", totalMinutesCompleted / 60.0), "h"));
        metricsGrid.add(createMetricCard("Temas dominados", completedTopicsCount + " de " + totalTopicsCount, overallSyllabusPercent + " %"));
        metricsGrid.add(createMetricCard("Materias activas", String.valueOf(subjects.size()), null));
        metricsGrid.setMaximumSize(new Dimension(Integer.MAX_VALUE, metricsGrid.getPreferredSize().height));
        metricsGrid.setAlignmentX(LEFT_ALIGNMENT);

        statsContent.add(metricsGrid);
        statsContent.add(Box.createRigidArea(new Dimension(0, 20)));

        JLabel sectionTitle = new JLabel("Avance por materia");
        sectionTitle.setFont(TemaFrancOS.letra(14f, Font.BOLD));
        statsContent.add(sectionTitle);
        statsContent.add(Box.createRigidArea(new Dimension(0, 10)));

        {
            for (Subject sub : subjects) {
                JPanel card = new JPanel(new BorderLayout(10, 10));
                card.setBorder(Estilo.tarjeta(12, 15));

                int progress = (int) sub.getProgressPercentage();

                int subTopicsCount = 0;
                int subCompletedTopicsCount = 0;
                for (Unit u : sub.getUnits()) {
                    for (Topic t : u.getTopics()) {
                        subTopicsCount++;
                        if (t.isCompleted()) subCompletedTopicsCount++;
                    }
                }

                int subPlannedMins = sessions.stream()
                        .filter(s -> s.getSubjectId().equals(sub.getId()))
                        .mapToInt(StudySession::getDurationMinutes)
                        .sum();

                JLabel subHeader = new JLabel("<html><b><font size='3'>" + sub.getName() + "</font></b> &nbsp;<font color='" + Estilo.gris() + "'>Profesor: " + (sub.getProfessor().isEmpty() ? "Sin asignar" : sub.getProfessor()) + " | " + subPlannedMins + " min/semana</font></html>");

                JProgressBar bar = new JProgressBar(0, 100);
                bar.setValue(progress);
                bar.setStringPainted(true);

                JLabel subInfo = new JLabel("Temas: " + subCompletedTopicsCount + "/" + subTopicsCount + " (" + progress + "%)");

                JPanel centerContainer = new JPanel(new BorderLayout(5, 5));
                centerContainer.setOpaque(false);
                centerContainer.add(bar, BorderLayout.CENTER);
                centerContainer.add(subInfo, BorderLayout.EAST);

                card.add(subHeader, BorderLayout.NORTH);
                card.add(centerContainer, BorderLayout.CENTER);
                card.setMaximumSize(new Dimension(Integer.MAX_VALUE, card.getPreferredSize().height));
                card.setAlignmentX(LEFT_ALIGNMENT);

                statsContent.add(card);
                statsContent.add(Box.createRigidArea(new Dimension(0, 10)));
            }
        }

        statsContent.revalidate();
        statsContent.repaint();
    }

    private JComponent createMetricCard(String title, String value, String unit) {
        Recuadro r = new Recuadro(title);
        r.setValor(value, unit);
        return r;
    }
}