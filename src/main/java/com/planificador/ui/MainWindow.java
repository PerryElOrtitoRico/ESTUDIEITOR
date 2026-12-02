package com.planificador.ui;

import com.francos.ui.BarraHerramientas;
import com.francos.ui.BarraLateral;
import com.francos.ui.Glifo;
import com.francos.ui.TemaFrancOS;
import com.planificador.model.StudySession;
import com.planificador.panel.PanelSincronizador;
import com.planificador.service.DataManager;
import com.planificador.service.PlanEstudio;
import com.planificador.service.StudyTimeStats;
import panel.cliente.ConexionPanel;
import panel.cliente.PanelCompartido;

import javax.swing.*;
import java.awt.*;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class MainWindow extends JFrame {
    /** Una sección de la barra lateral: su pantalla y, si tiene, la acción principal de la barra de herramientas. */
    private record Seccion(Glifo glifo, Color color, JComponent panel, String accion, Runnable hacer) { }

    private final Map<String, Seccion> secciones = new LinkedHashMap<>();
    private final CardLayout cartas = new CardLayout();
    private final JPanel centro = new JPanel(cartas);
    private final BarraHerramientas herramientas = new BarraHerramientas("Hoy");
    private BarraLateral lateral;
    private JMenuItem conexionPanel;
    private PanelCompartido panelCompartido;
    private PanelSincronizador sincronizador;
    private Path carpetaDatos;

    public MainWindow() {
        setTitle("ESTUDIEITOR");
        setSize(1280, 800);   // la barra lateral ocupa 176 px
        setMinimumSize(new Dimension(900, 600));
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        java.net.URL icono = MainWindow.class.getResource("/icono.png");
        if (icono != null) {
            setIconImage(new ImageIcon(icono).getImage());
        }

        initUI();
    }

    private void initUI() {
        TodayPanel hoy = new TodayPanel(this);
        WeeklyPanel semana = new WeeklyPanel(this);
        SubjectsPanel materias = new SubjectsPanel(this);
        DatesPanel fechas = new DatesPanel(this);
        // Colores de sistema de macOS para los mosaicos; el de Hoy es el acento de la app.
        secciones.put("Hoy", new Seccion(Glifo.HOY, TemaFrancOS.acento().vivo(), hoy, "Agregar estudio", hoy::agregarHoy));
        secciones.put("Guía semanal", new Seccion(Glifo.PLAN, new Color(0x5E5CE6), semana, "Agregar estudio", semana::agregar));
        secciones.put("Materias", new Seccion(Glifo.LIBRO, new Color(0x32ADE6), materias, "Nueva materia", materias::nuevaMateria));
        secciones.put("Fechas clave", new Seccion(Glifo.CALENDARIO, new Color(0xFF453A), fechas, "Agregar fecha", fechas::agregarFecha));
        secciones.put("Progreso", new Seccion(Glifo.PROGRESO, new Color(0xFF9F0A), new StatsPanel(this), null, null));
        secciones.put("Tiempo", new Seccion(Glifo.REGISTRO, new Color(0x30D158), new StudyTimePanel(this),
                "Pomodoro", () -> PomodoroDialog.mostrar(this)));
        secciones.put("Cursada", new Seccion(Glifo.METAS, new Color(0xBF5AF2), new CoursePanel(this), null, null));
        secciones.put("Historial", new Seccion(Glifo.RESUMEN, new Color(0x8E8E93), new HistorialPanel(), null, null));

        lateral = new BarraLateral().grupo("ESTUDIEITOR");
        secciones.forEach((nombre, s) -> {
            lateral.seccion(nombre, s.glifo(), s.color());
            centro.add(s.panel(), nombre);
        });
        lateral.alElegir(this::mostrar);

        JPanel derecha = new JPanel(new BorderLayout());
        derecha.add(herramientas, BorderLayout.NORTH);
        derecha.add(centro, BorderLayout.CENTER);
        JPanel raiz = new JPanel(new BorderLayout());
        raiz.add(lateral, BorderLayout.WEST);
        raiz.add(derecha, BorderLayout.CENTER);
        setContentPane(raiz);
        mostrar("Hoy");
        refreshAllPanels();

        JMenuBar barra = new JMenuBar();
        JMenu menuPanel = new JMenu("Panel");
        conexionPanel = new JMenuItem("Conexión con el panel…");
        conexionPanel.setEnabled(false); // se habilita con setPanel
        conexionPanel.addActionListener(e ->
                new DialogoPanel(this, panelCompartido, sincronizador, carpetaDatos).setVisible(true));
        menuPanel.add(conexionPanel);
        barra.add(menuPanel);
        setJMenuBar(barra);

        // La cola del panel cambia sola (envíos en otro hilo): la píldora se revisa cada tanto.
        new Timer(10_000, e -> actualizarAviso()).start();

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

    private void mostrar(String nombre) {
        Seccion s = secciones.get(nombre);
        if (s == null) return;
        cartas.show(centro, nombre);
        herramientas.setTitulo(nombre);
        if (s.accion() != null) herramientas.setAccion(s.accion(), e -> s.hacer().run());
        else herramientas.setExtra(null);
    }

    /** Conecta la ventana con el panel y habilita Panel > Conexión con el panel. Sin esto el menú queda apagado. */
    public void setPanel(PanelCompartido panel, PanelSincronizador sincronizador, Path carpeta) {
        this.panelCompartido = panel;
        this.sincronizador = sincronizador;
        this.carpetaDatos = carpeta;
        conexionPanel.setEnabled(panel != null && sincronizador != null && carpeta != null);
        actualizarAviso();
    }

    public void refreshAllPanels() {
        for (Seccion s : secciones.values()) {
            switch (s.panel()) {
                case TodayPanel p -> p.refresh();
                case WeeklyPanel p -> p.refresh();
                case SubjectsPanel p -> p.refresh();
                case DatesPanel p -> p.refresh();
                case StatsPanel p -> p.refresh();
                case StudyTimePanel p -> p.refresh();
                case CoursePanel p -> p.refresh();
                case HistorialPanel p -> p.refresh();
                default -> { }
            }
        }
        List<StudySession> semana = PlanEstudio.deLaSemana(DataManager.getInstance().getStudySessions(),
                StudyTimeStats.weekStart(LocalDate.now()));
        int hechos = semana.stream().filter(StudySession::isCompleted).mapToInt(StudySession::getDurationMinutes).sum();
        herramientas.setContexto(TextosPlanificador.horasSemana(hechos, PlanEstudio.minutos(semana)));
        actualizarAviso();
    }

    /** Píldora ámbar: copias en conflicto en la carpeta de datos, o envíos al panel que esperan. */
    private void actualizarAviso() {
        int conflictos = DataManager.getInstance().getConflictCount();
        int pendientes = 0;
        ConexionPanel c = panelCompartido == null ? null : panelCompartido.get();
        if (c != null && c.activo()) pendientes = c.pendientes();
        herramientas.setAviso(TextosPlanificador.aviso(conflictos, pendientes));
    }

    /** Elige una sección por su clave vieja (HOY, SEMANAL…) o por su nombre. */
    public void showCard(String cardName) {
        String nombre = switch (cardName) {
            case "HOY" -> "Hoy"; case "SEMANAL" -> "Guía semanal"; case "MATERIAS" -> "Materias";
            case "FECHAS" -> "Fechas clave"; case "STATS" -> "Progreso"; case "TIEMPO" -> "Tiempo";
            case "CURSADA" -> "Cursada"; case "HISTORIAL" -> "Historial"; default -> cardName;
        };
        lateral.elegir(nombre);
    }
}
