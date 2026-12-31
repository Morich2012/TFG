package es.upm.tfg.app.ui;

import android.content.Context;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;

import androidx.annotation.Nullable;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import es.upm.tfg.app.R;
import es.upm.tfg.app.TfgApp;
import es.upm.tfg.app.datos.AlmacenTokens;
import es.upm.tfg.app.datos.Finanzas;

/**
 * Campos donde se escriben bellotas: llevan el logo de la bellota y enseñan lo que valen en euros.
 * <ul>
 *   <li>Adulto: al lado sale un campo en euros enlazado; escribe en el que quiera y el otro se
 *   rellena solo (así se hace una idea de lo que paga).</li>
 *   <li>Hijo: dentro del campo, «= 2,50 €», que cambia mientras escribe (así ve lo que valen de
 *   verdad).</li>
 * </ul>
 * Si la familia no tiene cambio a euros, solo pone la bellota.
 */
final class CampoEuros {

    private CampoEuros() {
    }

    static void poner(TextInputLayout campo) {
        EditText bellotas = campo.getEditText();
        if (bellotas == null) {
            return;
        }
        campo.setStartIconDrawable(R.drawable.ic_bellota);
        campo.setStartIconTintList(null);
        campo.setStartIconContentDescription(R.string.bellotas);
        Context c = campo.getContext();
        int porEuro = Cambio.de(c);
        if (porEuro <= 0) {
            return;
        }
        AlmacenTokens.SesionGuardada s = ((TfgApp) c.getApplicationContext()).almacen().sesion();
        if (s != null && s.esAdulto()) {
            dobleCampo(campo, bellotas, porEuro);
        } else {
            sufijo(campo, bellotas, porEuro);
        }
    }

    /**
     * El título encima del campo: si la familia tiene cambio a euros, dice que se puede escribir en
     * bellotas o en euros (la pista de dentro del campo, corta, no se corta).
     */
    static void titulo(android.widget.TextView titulo, @androidx.annotation.StringRes int solo,
                       @androidx.annotation.StringRes int conEuros) {
        titulo.setText(Cambio.de(titulo.getContext()) > 0 ? conEuros : solo);
    }

    /** «2,50» (sin el símbolo) a partir de bellotas, redondeando al céntimo. */
    static String euros(long bellotas, int porEuro) {
        return Finanzas.eurosAproximados(bellotas, porEuro);
    }

    private static void sufijo(TextInputLayout campo, EditText bellotas, int porEuro) {
        Runnable pintar = () -> {
            long n = Dialogos.numero(bellotas.getText());
            campo.setSuffixText(n > 0 ? campo.getContext().getString(R.string.igual_euros, euros(n, porEuro)) : null);
        };
        bellotas.addTextChangedListener(new Cambios(pintar));
        pintar.run();
    }

    private static void dobleCampo(TextInputLayout campo, EditText bellotas, int porEuro) {
        ViewGroup padre = (ViewGroup) campo.getParent();
        if (!(padre instanceof LinearLayout)) {
            return;
        }
        Context c = campo.getContext();
        float dp = c.getResources().getDisplayMetrics().density;
        int posicion = padre.indexOfChild(campo);
        ViewGroup.LayoutParams sitio = campo.getLayoutParams();
        padre.removeView(campo);

        LinearLayout fila = new LinearLayout(c);
        fila.setOrientation(LinearLayout.HORIZONTAL);
        fila.setBaselineAligned(false);
        padre.addView(fila, posicion, sitio);
        fila.addView(campo, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.25f));

        TextInputLayout campoEuros = new TextInputLayout(c);
        campoEuros.setHint(R.string.euros);
        campoEuros.setSuffixText("€");
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMarginStart(Math.round(8 * dp));
        fila.addView(campoEuros, lp);
        TextInputEditText euros = new TextInputEditText(campoEuros.getContext());
        euros.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        euros.setFilters(new InputFilter[]{new InputFilter.LengthFilter(9)});
        euros.setImeOptions(bellotas.getImeOptions());
        campoEuros.addView(euros, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        // El que escribe manda: evita que cada campo vuelva a cambiar al otro sin fin.
        boolean[] escribiendo = {false};
        bellotas.addTextChangedListener(new Cambios(() -> {
            if (escribiendo[0]) {
                return;
            }
            escribiendo[0] = true;
            String texto = AccesoAdultoActivity.texto(bellotas.getText());
            euros.setText(texto.isEmpty() ? "" : euros(Dialogos.numero(texto), porEuro));
            escribiendo[0] = false;
        }));
        euros.addTextChangedListener(new Cambios(() -> {
            if (escribiendo[0]) {
                return;
            }
            escribiendo[0] = true;
            long n = Finanzas.monedasDeEuros(AccesoAdultoActivity.texto(euros.getText()), porEuro);
            bellotas.setText(n < 0 ? "" : String.valueOf(n));
            escribiendo[0] = false;
        }));
        String inicial = AccesoAdultoActivity.texto(bellotas.getText());
        if (!inicial.isEmpty()) {
            escribiendo[0] = true;
            euros.setText(euros(Dialogos.numero(inicial), porEuro));
            escribiendo[0] = false;
        }
    }

    /** TextWatcher que solo avisa después de cada cambio. */
    private static final class Cambios implements TextWatcher {
        private final Runnable despues;

        Cambios(Runnable despues) {
            this.despues = despues;
        }

        @Override
        public void beforeTextChanged(CharSequence s, int i, int c, int d) {
        }

        @Override
        public void onTextChanged(CharSequence s, int i, int c, int d) {
        }

        @Override
        public void afterTextChanged(@Nullable Editable s) {
            despues.run();
        }
    }
}
