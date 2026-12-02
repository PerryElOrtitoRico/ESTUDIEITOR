package com.planificador.ui;

import com.planificador.panel.PanelSincronizador;
import com.planificador.service.DataManager;
import panel.cliente.PanelCompartido;

import javax.swing.*;
import java.awt.*;
import java.nio.file.Path;

public class MainWindow extends JFrame {
    private JTabbedPane tabs;
    private JMenuItem conexionPanel;
    private PanelCompartido panelCompartido;
    private PanelSincronizador sincronizador;
    private Path carpetaDatos;

    public MainWindow() {
        setTitle("ESTUDIEITOR");
        setSize(1100, 720);
        setMinimumSize(new Dimension(900, 600));
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        java.net.URL icono = MainWindow.class.getResource("/icono.png");
        if (icono != null) {
            setIconImage(new ImageIcon(icono).getImage());
        }

        initUI();
    }

    private void initUI() {
        // Pestañas arriba, como RUTINEITOR
        tabs = new JTabbedPane();
        tabs.addTab("Hoy", new TodayPanel(this));
        tabs.addTab("Guía semanal", new WeeklyPanel(this));
        tabs.addTab("Materias", new SubjectsPanel(this));
        tabs.addTab("Fechas clave", new DatesPanel(this));
        tabs.addTab("Progreso", new StatsPanel(this));
        tabs.addTab("Tiempo", new StudyTimePanel(this));
        tabs.addTab("Cursada", new CoursePanel(this));
        tabs.addTab("Historial", new HistorialPanel());
        setContentPane(tabs);
        refreshAllPanels();   // título con las copias en conflicto, si hay

        JMenuBar barra = new JMenuBar();
        JMenu menuPanel = new JMenu("Panel");
        conexionPanel = new JMenuItem("Conexión con el panel…");
        conexionPanel.setEnabled(false); // se habilita con setPanel
        conexionPanel.addActionListener(e ->
                new DialogoPanel(this, panelCompartido, sincronizador, carpetaDatos).setVisible(true));
        menuPanel.add(conexionPanel);
        barra.add(menuPanel);
        setJMenuBar(barra);

        DataManager dm = DataManager.getInstance();
        // Tras un "no se pisaron" los datos se recargaron: las pantallas muestran lo nuevo.
        dm.setSaveErrorListener(msg -> SwingUtilities.invokeLater(() -> {
            JOptionPane.showMessageDialog(this, msg, "Aviso al guardar", JOptionPane.WARNING_MESSAGE);
            refreshAllPanels();
        }));
        // Al volver a la ventana se relee la carpeta: trae lo que Syncthing sincronizó desde el celular o la tablet.
        // No corre con un diálogo modal abierto (la ventana no se activa hasta que se cierra).
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override public void windowActivated(java.awt.event.WindowEvent e) {
                if (DataManager.getInstance().recargar()) refreshAllPanels();
            }
        });
        if (dm.getLoadWarning() != null) {
            SwingUtilities.invokeLater(() ->
                    JOptionPane.showMessageDialog(this, dm.getLoadWarning(), "Datos dañados", JOptionPane.WARNING_MESSAGE));
        }
    }

    /** Conecta la ventana con el panel y habilita Panel > Conexión con el panel. Sin esto el menú queda apagado. */
    public void setPanel(PanelCompartido panel, PanelSincronizador sincronizador, Path carpeta) {
        this.panelCompartido = panel;
        this.sincronizador = sincronizador;
        this.carpetaDatos = carpeta;
        conexionPanel.setEnabled(panel != null && sincronizador != null && carpeta != null);
    }

    public void refreshAllPanels() {
        int n = DataManager.getInstance().getConflictCount();
        setTitle(n > 0 ? "ESTUDIEITOR — " + n + " copia(s) en conflicto en la carpeta de datos" : "ESTUDIEITOR");
        for (Component comp : tabs.getComponents()) {
            if (comp instanceof TodayPanel) ((TodayPanel) comp).refresh();
            if (comp instanceof WeeklyPanel) ((WeeklyPanel) comp).refresh();
            if (comp instanceof SubjectsPanel) ((SubjectsPanel) comp).refresh();
            if (comp instanceof DatesPanel) ((DatesPanel) comp).refresh();
            if (comp instanceof StatsPanel) ((StatsPanel) comp).refresh();
            if (comp instanceof StudyTimePanel) ((StudyTimePanel) comp).refresh();
            if (comp instanceof CoursePanel) ((CoursePanel) comp).refresh();
            if (comp instanceof HistorialPanel) ((HistorialPanel) comp).refresh();
        }
    }

    public void showCard(String cardName) {
        int i = switch (cardName) {
            case "HOY" -> 0; case "SEMANAL" -> 1; case "MATERIAS" -> 2; case "FECHAS" -> 3;
            case "STATS" -> 4; case "TIEMPO" -> 5; case "CURSADA" -> 6; case "HISTORIAL" -> 7; default -> -1;
        };
        if (i >= 0) tabs.setSelectedIndex(i);
    }
}