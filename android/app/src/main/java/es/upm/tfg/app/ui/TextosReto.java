package es.upm.tfg.app.ui;

import android.content.Context;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.Dto;

/** Textos de un reto que se repiten en la pantalla de retos y en la pestaña Tareas del hijo. */
final class TextosReto {

    private TextosReto() {
    }

    /** Cómo va, en palabras, con las cuentas del servidor; en tercera persona si lo mira un adulto. */
    static String progreso(Context c, Dto.Reto r, boolean adulto) {
        Dto.ProgresoReto p = r.progreso;
        if (p == null) {
            return null;
        }
        long valor = p.valor == null ? 0 : p.valor;
        String texto;
        switch (r.tipo) {
            case "AHORRAR_CANTIDAD":
                texto = c.getString(t(adulto, R.string.reto_lleva, R.string.reto_lleva_adulto),
                        Textos.monedas(c, valor), Textos.monedas(c, r.objetivo));
                break;
            case "COMPLETAR_TAREAS":
                texto = c.getString(R.string.reto_lleva_tareas, valor, r.objetivo);
                break;
            case "CUMPLIR_PRESUPUESTO":
                texto = c.getString(p.vaBien
                        ? t(adulto, R.string.reto_dentro_presupuesto, R.string.reto_dentro_presupuesto_adulto)
                        : t(adulto, R.string.reto_fuera_presupuesto, R.string.reto_fuera_presupuesto_adulto));
                break;
            case "NO_GASTAR_EN_CATEGORIA":
                texto = valor == 0 ? c.getString(t(adulto, R.string.reto_nada_gastado, R.string.reto_nada_gastado_adulto))
                        : c.getString(t(adulto, R.string.reto_has_gastado, R.string.reto_has_gastado_adulto), Textos.monedas(c, valor));
                break;
            case "TASA_AHORRO":
                texto = c.getString(t(adulto, R.string.reto_tasa, R.string.reto_tasa_adulto), valor, r.objetivo);
                break;
            case "NO_TOCAR_HUCHA":
                texto = c.getString(valor == 0
                        ? t(adulto, R.string.reto_huchas_intactas, R.string.reto_huchas_intactas_adulto)
                        : t(adulto, R.string.reto_huchas_tocadas, R.string.reto_huchas_tocadas_adulto));
                break;
            case "SALDO_MINIMO":
                texto = c.getString(t(adulto, R.string.reto_saldo_minimo, R.string.reto_saldo_minimo_adulto),
                        Textos.monedas(c, valor));
                break;
            default:
                texto = c.getString(t(adulto, R.string.reto_gastar_menos, R.string.reto_gastar_menos_adulto),
                        Textos.monedas(c, valor), Textos.monedas(c, p.referencia == null ? 0 : p.referencia));
        }
        return texto + " " + c.getString(p.vaBien ? t(adulto, R.string.reto_va_bien, R.string.reto_va_bien_adulto)
                : t(adulto, R.string.reto_va_mal, R.string.reto_va_mal_adulto));
    }

    /** El texto para el hijo («Llevas…») o, si lo mira un adulto, su versión en tercera persona («Lleva…»). */
    private static int t(boolean adulto, int hijo, int paraAdulto) {
        return adulto ? paraAdulto : hijo;
    }

    /** Barra solo en los que tienen una cantidad que alcanzar. */
    static Integer barra(Dto.Reto r) {
        if (r.progreso == null || r.progreso.valor == null || r.objetivo == null
                || !("AHORRAR_CANTIDAD".equals(r.tipo) || "COMPLETAR_TAREAS".equals(r.tipo))) {
            return null;
        }
        return (int) Math.min(100, Math.max(0, r.progreso.valor * 100 / r.objetivo));
    }
}
