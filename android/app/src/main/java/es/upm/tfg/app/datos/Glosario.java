package es.upm.tfg.app.datos;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Palabras de dinero que un niño puede no entender («interés», «inflación», «comisión»...) y dónde
 * aparecen en un texto. La app las marca con un «?» que abre la explicación (ui/Ayuda) y las reúne
 * en el «Diccionario del dinero». Aquí solo está la búsqueda, para poder probarla sin Android; las
 * explicaciones están en strings.xml.
 */
public final class Glosario {

    /** Cada palabra con las formas en que aparece en los textos de la app. El orden importa: las más largas primero. */
    public enum Termino {
        INTERES_COMPUESTO("inter[eé]s compuesto"),
        INTERES_SIMPLE("inter[eé]s simple"),
        INTERES("inter[eé]s(?:es)?"),
        PORCENTAJE("porcentajes?|por ciento"),
        AHORRAR("ahorr(?:ar|o|os|as|a|amos|ando|ado|ada)"),
        PAGA("(?:la|tu|su|una|cada|próxima|siguiente) pagas?|paga semanal"),
        MONEDA("monedas?"),
        MONEDERO("monederos?"),
        META("metas?"),
        HUCHA_BLOQUEADA("huchas? bloqueadas?|bloquear(?:la)?"),
        INFLACION("inflaci[oó]n"),
        PRESUPUESTO("presupuestos?"),
        PRECIO_UNIDAD("precio (?:por|de cada) unidad|precio unitario|packs?"),
        OFERTA_DEMANDA("oferta y demanda|escasez|existencias"),
        SUSCRIPCION("suscripci[oó]n(?:es)?|suscrib\\p{L}*|gastos? recurrentes?"),
        PRESTAMO("pr[eé]stamos?|prest(?:ar|a|as|ado|ada|arle|arte)|cr[eé]ditos?"),
        DEUDA("deudas?"),
        PLAZO("plazos?|vencid[oa]s?"),
        COMISION("comisi[oó]n(?:es)?"),
        ADELANTO("adelantos?|adelantar"),
        IMPUESTO("impuestos?"),
        BIEN_COMUN("bote com[uú]n|bien(?:es)? com[uú]n(?:es)?"),
        RESPALDO("respaldad[oa]s?|respaldo"),
        DONACION("donaci[oó]n(?:es)?|donar|donado"),
        SERVICIO("servicios?|contratos?|contratar"),
        COMPRA_IMPULSIVA("lista de deseos|impulsiv[oa]s?|caprichos?"),
        TRANSFERENCIA("transferencias?|transferir"),
        TIPO_CAMBIO("tipo de cambio"),
        COSTE_OPORTUNIDAD("coste de oportunidad"),
        GRATIFICACION_DIFERIDA("gratificaci[oó]n diferida"),
        PODER_ADQUISITIVO("poder adquisitivo"),
        EMPRENDER("emprendimiento|emprender");

        final Pattern patron;

        Termino(String formas) {
            // Palabra entera: sin letras justo antes ni justo después.
            patron = Pattern.compile("(?<!\\p{L})(?:" + formas + ")(?!\\p{L})",
                    Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
        }
    }

    /** Un trozo del texto que es una palabra del glosario. */
    public static final class Coincidencia {
        public final int inicio;
        public final int fin;
        public final Termino termino;

        Coincidencia(int inicio, int fin, Termino termino) {
            this.inicio = inicio;
            this.fin = fin;
            this.termino = termino;
        }
    }

    private Glosario() {
    }

    /**
     * La primera vez que sale cada palabra en el texto, sin solapes («interés compuesto» gana a
     * «interés»), ordenadas por posición. Solo la primera, para no llenar el texto de «?».
     */
    public static List<Coincidencia> buscar(CharSequence texto) {
        List<Coincidencia> encontradas = new ArrayList<>();
        if (texto == null || texto.length() == 0) {
            return encontradas;
        }
        for (Termino t : Termino.values()) {
            Matcher m = t.patron.matcher(texto);
            while (m.find()) {
                if (libre(encontradas, m.start(), m.end())) {
                    encontradas.add(new Coincidencia(m.start(), m.end(), t));
                    break;
                }
            }
        }
        encontradas.sort(Comparator.comparingInt(c -> c.inicio));
        return encontradas;
    }

    private static boolean libre(List<Coincidencia> ya, int inicio, int fin) {
        for (Coincidencia c : ya) {
            if (inicio < c.fin && c.inicio < fin) {
                return false;
            }
        }
        return true;
    }
}
