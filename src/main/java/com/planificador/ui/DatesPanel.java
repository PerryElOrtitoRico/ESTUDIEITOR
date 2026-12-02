package com.planificador.ui;

import com.francos.ui.EstadoVacio;

import com.planificador.model.ImportantDate;
import com.planificador.model.Subject;
import com.planificador.service.Countdown;
import com.planificador.service.DataManager;

import javax.swing.*;
import java.awt.*;
import java.time.LocalDate;
import java.util.List;

public class DatesPanel extends JPanel {
    private MainWindow mainFrame;
    private JPanel datesList;

    public DatesPanel() {
        this(null);
    }

    public DatesPanel(MainWindow mainFrame) {
        this.mainFrame = mainFrame;
        setLayout(new BorderLayout(15, 15));
        setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        initUI();
    }

    private void initUI() {
        // El título y «Agregar fecha» están en la barra de herramientas de la ventana.
        datesList = new JPanel();
        datesList.setLayout(new BoxLayout(datesList, BoxLayout.Y_AXIS));
        JScrollPane scrollPane = new JScrollPane(datesList);
        scrollPane.setBorder(null);

        add(scrollPane, BorderLayout.CENTER);

        refresh();
    }

    public void refresh() {
        datesList.removeAll();
        List<ImportantDate> list = DataManager.getInstance().getImportantDates();

        if (list.isEmpty()) {
            datesList.add(new EstadoVacio("Sin fechas clave",
                    "Anotá parciales, TP y finales: la pantalla «Hoy» te muestra cuántos días faltan.",
                    "Agregar fecha", this::agregarFecha));
        } else {
            for (ImportantDate d : list) {
                Subject s = DataManager.getInstance().getSubjectById(d.getSubjectId());
                String subName = s != null ? s.getName() : "General";

                JPanel card = new JPanel(new BorderLayout());
                card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 65));
                card.setBorder(Estilo.tarjeta(10, 12));

                Long daysRem = Countdown.daysUntil(d.getDate(), LocalDate.now());
                String daysText = daysRem == null ? "Fecha inválida"
                        : daysRem == 0 ? "¡Hoy!" : (daysRem > 0 ? "Faltan " + daysRem + " días" : "Pasó hace " + Math.abs(daysRem) + " días");

                JLabel lbl = new JLabel("<html><b>" + d.getTitle() + "</b> (" + subName + ") - Fecha: " + d.getDate() + " | <font color='" + (daysRem != null && daysRem >= 0 && daysRem <= 7 ? Estilo.urgente() : Estilo.gris()) + "'><b>" + daysText + "</b></font></html>");
                card.add(lbl, BorderLayout.CENTER);

                JButton delBtn = new JButton("Eliminar");
                delBtn.addActionListener(e -> {
                    DataManager.getInstance().removeImportantDate(d.getId());
                    if (mainFrame != null) {
                        mainFrame.refreshAllPanels();
                    } else {
                        refresh();
                    }
                });
                card.add(delBtn, BorderLayout.EAST);

                datesList.add(card);
                datesList.add(Box.createRigidArea(new Dimension(0, 8)));
            }
        }

        datesList.revalidate();
        datesList.repaint();
    }

    /** La acción principal de Fechas clave (botón de la barra de herramientas). */
    void agregarFecha() {
        JTextField titleField = new JTextField();
        JTextField dateField = new JTextField(LocalDate.now().toString());
        JComboBox<String> typeCombo = new JComboBox<>(new String[]{"parcial", "final", "tp", "entrega"});

        List<Subject> subs = DataManager.getInstance().getSubjects();
        String[] subNames = subs.isEmpty() ? new String[]{"General"} : subs.stream().map(Subject::getName).toArray(String[]::new);
        JComboBox<String> subCombo = new JComboBox<>(subNames);

        Object[] message = {
                "Título del examen/entrega:", titleField,
                "Materia relacionada:", subCombo,
                "Fecha (YYYY-MM-DD):", dateField,
                "Tipo de evaluación:", typeCombo
        };

        int option = JOptionPane.showConfirmDialog(this, message, "Nueva Fecha Importante", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (option == JOptionPane.OK_OPTION && !titleField.getText().trim().isEmpty()) {
            String selectedSubId = (subs.isEmpty() || subCombo.getSelectedIndex() >= subs.size())
                    ? "general"
                    : subs.get(subCombo.getSelectedIndex()).getId();
            if (Countdown.daysUntil(dateField.getText().trim(), LocalDate.now()) == null) {
                JOptionPane.showMessageDialog(this, "La fecha no es válida. Usá el formato AAAA-MM-DD (por ejemplo "
                        + LocalDate.now() + ").", "Fecha inválida", JOptionPane.WARNING_MESSAGE);
                return;
            }

            ImportantDate newDate = new ImportantDate(
                    "d_" + System.currentTimeMillis(),
                    titleField.getText().trim(),
                    selectedSubId,
                    dateField.getText().trim(),
                    (String) typeCombo.getSelectedItem(),
                    ""
            );
            DataManager.getInstance().addImportantDate(newDate);
            if (mainFrame != null) {
                mainFrame.refreshAllPanels();
            } else {
                refresh();
            }
        }
    }
}