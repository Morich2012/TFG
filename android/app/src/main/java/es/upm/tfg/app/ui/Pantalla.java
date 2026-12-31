package es.upm.tfg.app.ui;

import android.graphics.Color;
import android.graphics.Rect;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.AlmacenTokens;

/**
 * Base de todas las pantallas: pone sonido a lo que se pulsa sin tocar cada botón. Al levantar el
 * dedo sobre un botón relleno (¡Hecha!, Aportar, Guardar…) suena un toque de madera, y sobre un chip
 * una nota corta. Los botones de texto, las filas y la barra de abajo no suenan, para no cansar. Lo
 * demás (bellotas, logros, aplausos) lo pide cada pantalla en su momento con {@link Sonidos}. También
 * marca en el menú ⋮ si los sonidos están puestos.
 *
 * <p>Las pantallas con guía de la ardilla devuelven sus pasos en {@link #pasosGuia()} y llaman a
 * {@link #guiaSiToca()} cuando ya se ve el contenido: sale una vez por miembro y móvil, y el menú ⋮
 * gana la opción «Ver la guía» para repetirla.
 */
public abstract class Pantalla extends AppCompatActivity {

    /** Lo que había bajo el dedo al tocar la pantalla; suena si el dedo se levanta encima. */
    private View tocado;
    private final Rect caja = new Rect();
    /** Si ya ha empezado alguna carga (el primer estado, vacío, no cuenta para la guía). */
    private boolean haCargado;

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        int accion = ev.getActionMasked();
        if (accion == MotionEvent.ACTION_DOWN) {
            tocado = sonoro(getWindow().getDecorView(), (int) ev.getRawX(), (int) ev.getRawY());
        } else if (accion == MotionEvent.ACTION_UP && tocado != null) {
            // Antes de que el botón reciba el «levantar»: si sigue pulsado no se ha deslizado la lista.
            if (tocado.isPressed() && dentro(tocado, (int) ev.getRawX(), (int) ev.getRawY())) {
                Sonidos.tocar(this, tocado instanceof Chip ? Sonidos.POP : Sonidos.TOQUE);
            }
            tocado = null;
        } else if (accion == MotionEvent.ACTION_CANCEL) {
            tocado = null;
        }
        return super.dispatchTouchEvent(ev);
    }

    /** El chip o botón relleno, visible y activo, que hay en ese punto de la pantalla (o null). */
    private View sonoro(View v, int x, int y) {
        if (v.getVisibility() != View.VISIBLE || !dentro(v, x, y)) {
            return null;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = g.getChildCount() - 1; i >= 0; i--) {
                View encontrado = sonoro(g.getChildAt(i), x, y);
                if (encontrado != null) {
                    return encontrado;
                }
            }
        }
        if (!v.isEnabled() || !v.isClickable()) {
            return null;
        }
        if (v instanceof Chip) {
            return v;
        }
        if (v instanceof MaterialButton) {
            // Relleno = con color de fondo (no los de texto ni los de contorno, que lo tienen transparente).
            MaterialButton b = (MaterialButton) v;
            return b.getBackgroundTintList() != null
                    && Color.alpha(b.getBackgroundTintList().getDefaultColor()) > 0 ? v : null;
        }
        return null;
    }

    private boolean dentro(View v, int x, int y) {
        return v.getGlobalVisibleRect(caja) && caja.contains(x, y);
    }

    /** Los pasos de la guía de esta pantalla, o null si no tiene. */
    protected Guia.Paso[] pasosGuia() {
        return null;
    }

    /** La guía de la pantalla, si este miembro aún no la ha visto en este móvil. */
    protected final void guiaSiToca() {
        guia(false);
    }

    /**
     * Para llamar con cada estado nuevo: al terminar la primera carga sin error, la guía si toca (un
     * poco después, cuando las listas ya se han colocado y se pueden señalar).
     */
    protected final void guiaTrasCargar(boolean cargando, boolean conError) {
        if (cargando) {
            haCargado = true;
        } else if (haCargado && !conError && pasosGuia() != null) {
            getWindow().getDecorView().postDelayed(() -> {
                if (!isFinishing()) {
                    guiaSiToca();
                }
            }, 350);
        }
    }

    private void guia(boolean otraVez) {
        Guia.Paso[] pasos = pasosGuia();
        AlmacenTokens.SesionGuardada s = Navegacion.app(this).almacen().sesion();
        if (pasos == null || s == null) {
            return;
        }
        String clave = getClass().getSimpleName() + "-" + s.familiaId + "-" + s.miembroId;
        int ardilla = s.esAdulto() ? R.drawable.ardilla_1 : Ardilla.dibujo();
        int presentacion = presentacionGuia(s.esAdulto());
        if (otraVez) {
            Guia.mostrar(this, clave, ardilla, presentacion, pasos);
        } else {
            Guia.mostrarSiToca(this, clave, ardilla, presentacion, pasos);
        }
    }

    /** Solo la guía del Inicio empieza con la presentación de Ardi; las demás pantallas, no. */
    protected int presentacionGuia(boolean adulto) {
        return 0;
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        return pasosGuia() != null || super.onCreateOptionsMenu(menu);
    }

    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        MenuItem sonidos = menu.findItem(R.id.sonidos);
        if (sonidos != null) {
            sonidos.setChecked(Sonidos.activados(this));
        }
        if (pasosGuia() != null) {
            MenuItem guia = menu.findItem(R.id.ver_guia);
            if (guia == null) {
                menu.add(Menu.NONE, R.id.ver_guia, Menu.NONE, R.string.ver_guia);
            } else {
                guia.setVisible(true);
            }
        }
        return super.onPrepareOptionsMenu(menu);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == R.id.ver_guia) {
            guia(true);
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}
