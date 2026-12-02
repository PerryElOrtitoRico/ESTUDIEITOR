package com.planificador.app.ui;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.planificador.app.R;
import com.planificador.app.datos.Datos;
import com.planificador.app.datos.Rutas;
import com.planificador.service.DataManager;

/** Pantalla principal: barra superior, pestañas abajo y la pantalla elegida. Sin permiso de archivos muestra cómo darlo y no toca nada. */
public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        // Arriba y abajo los toman la barra superior y la de navegación; acá van los costados (muesca, apaisado)
        // y el teclado, que con la ventana de borde a borde ya no achica el contenido solo.
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.raiz), (v, in) -> {
            Insets lados = in.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            int teclado = in.getInsets(WindowInsetsCompat.Type.ime()).bottom;
            int gestos = in.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom;
            v.setPadding(lados.left, 0, lados.right, Math.max(0, teclado - gestos));
            return in;
        });
        MaterialToolbar barra = findViewById(R.id.barra);
        barra.setNavigationContentDescription("Volver");
        barra.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        findViewById(R.id.dar_permiso).setOnClickListener(v -> startActivity(
                new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + getPackageName()))));
        BottomNavigationView nav = findViewById(R.id.navegacion);
        // Tocar la pestaña en la que ya estás (p. ej. Más desde Materias) vuelve a su pantalla principal.
        nav.setOnItemReselectedListener(item -> nav.post(this::mostrar));
        nav.setOnItemSelectedListener(item -> {
            nav.post(this::mostrar);   // el ítem elegido se actualiza después de este oyente
            return true;
        });
        // Android 13+: sin este permiso no suenan ni se ven los avisos de fin de fase.
        if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        boolean permiso = Rutas.tienePermiso();
        findViewById(R.id.sin_permiso).setVisibility(permiso ? View.GONE : View.VISIBLE);
        findViewById(R.id.contenido).setVisibility(permiso ? View.VISIBLE : View.GONE);
        findViewById(R.id.navegacion).setVisibility(permiso ? View.VISIBLE : View.GONE);
        if (!permiso) return;
        Datos.asegurar(this);
        DataManager.getInstance().recargar();
        ControlReloj.recuperar(this);
        // Al recrearse (p. ej. al girar) Reloj e Historial no ponen título: va el de la pestaña. Las demás lo pisan.
        BottomNavigationView nav = findViewById(R.id.navegacion);
        titulo(String.valueOf(nav.getMenu().findItem(nav.getSelectedItemId()).getTitle()));
        // Solo la primera vez: después cada pestaña se refresca sola en su onResume.
        if (getSupportFragmentManager().findFragmentById(R.id.contenido) == null) mostrar();
    }

    /** Muestra la pestaña elegida (y descarta las pantallas abiertas desde Más). */
    private void mostrar() {
        BottomNavigationView nav = findViewById(R.id.navegacion);
        int id = nav.getSelectedItemId();
        androidx.fragment.app.Fragment f = id == R.id.nav_reloj ? new RelojFragment()
                : id == R.id.nav_guia ? new GuiaFragment()
                : id == R.id.nav_historial ? new HistorialFragment()
                : id == R.id.nav_mas ? new MasFragment()
                : new HoyFragment();
        androidx.fragment.app.FragmentManager fm = getSupportFragmentManager();
        if (fm.isStateSaved()) return;
        titulo(String.valueOf(nav.getMenu().findItem(id).getTitle()));
        volver(false);
        fm.popBackStack(null, androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE);
        fm.beginTransaction().replace(R.id.contenido, f).commit();
    }

    void titulo(String s) {
        this.<MaterialToolbar>findViewById(R.id.barra).setTitle(s);
    }

    /** Flecha atrás en la barra superior (pantallas abiertas desde Más). */
    void volver(boolean si) {
        // Sin flecha va null: setNavigationIcon(0) busca el recurso 0 y se cae.
        MaterialToolbar barra = findViewById(R.id.barra);
        if (si) barra.setNavigationIcon(R.drawable.ic_volver);
        else barra.setNavigationIcon(null);
    }

    /** Abre una pantalla encima de la actual (desde Más); atrás vuelve. */
    void abrir(androidx.fragment.app.Fragment f) {
        if (getSupportFragmentManager().isStateSaved()) return;
        Bundle args = new Bundle();
        args.putBoolean(PantallaBase.CON_VOLVER, true);
        f.setArguments(args);
        getSupportFragmentManager().beginTransaction().replace(R.id.contenido, f).addToBackStack(null).commit();
    }

    /**
     * ▶ Cronómetro de una sesión de la guía: deja listo el cronómetro (sin arrancarlo) y va a la pestaña Reloj.
     * Si ya hay un reloj andando o a medias, no lo pisa.
     */
    void cronometroDe(com.planificador.model.StudySession s) {
        boolean[] ocupado = {false};
        ControlReloj.cambiar(this, x -> {
            // Se decide dentro del candado: nunca pisa un reloj andando, a medias, en descanso o con nota escrita.
            // Los ciclos de un Pomodoro terminado sí se descartan (solo cambian cuándo llega el descanso largo).
            if (x != null && (x.corriendo || x.estudiadoSeg > 0 || x.restanteSeg != x.faseSeg || !x.esEstudio()
                    || x.note != null)) {
                ocupado[0] = true;
                return new com.planificador.app.logica.Reloj.Resultado(x, null, false);
            }
            return new com.planificador.app.logica.Reloj.Resultado(com.planificador.app.logica.Reloj.nuevoCronometro(
                    s.getDurationMinutes(), s.getSubjectId(), s.getTopicDescription(), s.getId()), null, false);
        });
        if (ocupado[0]) {
            Vistas.aviso(this, "Ya hay un reloj en curso. Terminalo o descartalo en la pestaña Reloj.");
            return;
        }
        BottomNavigationView nav = findViewById(R.id.navegacion);
        nav.setSelectedItemId(R.id.nav_reloj);
    }
}
