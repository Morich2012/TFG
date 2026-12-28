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

/**
 * Base de todas las pantallas: pone sonido a lo que se pulsa sin tocar cada botón. Al levantar el
 * dedo sobre un botón relleno (¡Hecha!, Aportar, Guardar…) suena un toque de madera, y sobre un chip
 * una nota corta. Los botones de texto, las filas y la barra de abajo no suenan, para no cansar. Lo
 * demás (bellotas, logros, aplausos) lo pide cada pantalla en su momento con {@link Sonidos}. También
 * marca en el menú ⋮ si los sonidos están puestos.
 */
public abstract class Pantalla extends AppCompatActivity {

    /** Lo que había bajo el dedo al tocar la pantalla; suena si el dedo se levanta encima. */
    private View tocado;
    private final Rect caja = new Rect();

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

    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        MenuItem sonidos = menu.findItem(R.id.sonidos);
        if (sonidos != null) {
            sonidos.setChecked(Sonidos.activados(this));
        }
        return super.onPrepareOptionsMenu(menu);
    }
}
