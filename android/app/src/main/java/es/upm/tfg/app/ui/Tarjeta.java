package es.upm.tfg.app.ui;

import java.util.Objects;

/**
 * Lo que se pinta en una fila de las listas de tienda, compras, pagos y huchas: título, una cifra
 * destacada, una explicación, una barra de progreso opcional y hasta dos botones. Los ViewModels
 * preparan las tarjetas y la vista solo las pinta, así cada pantalla no necesita su adaptador.
 */
final class Tarjeta {

    final String clave;
    final String titulo;
    final String cifra;
    /** La cifra son bellotas: lleva el logo al lado. */
    final boolean cifraBellotas;
    /** La cifra son puntos de nivel: lleva la estrella delante. */
    final boolean cifraXp;
    /** Los botones mueven bellotas (meter, sacar…): llevan el logo. */
    final boolean botonesBellota;
    final String detalle;
    /** 0-100, o null para no mostrar barra. */
    final Integer progreso;
    final String textoSecundario;
    final Runnable secundaria;
    final String textoPrincipal;
    final Runnable principal;
    final boolean principalActivo;
    /** Al pulsar la tarjeta entera (p. ej. para editar), o null. */
    final Runnable alPulsar;
    /** Tarro de la hucha (0-100), o null para no dibujarlo. */
    final Integer tarro;
    final boolean tarroBloqueado;
    final String tarroDescripcion;
    /** Dibujo y color que ha elegido el hijo para el tarro (icono de la hucha), o null. */
    final String tarroEstilo;
    final Runnable alTocarTarro;
    /** Lo que dice la ardilla en un bocadillo, o null. */
    final String ardilla;
    /** Dibujo a la izquierda (p. ej. el icono de una recompensa), o null. */
    final Integer icono;
    /** Fondo del icono (p. ej. el sobre del presupuesto); null = el cuadrado claro de siempre. */
    final Integer fondoIcono;
    /** Color de la barra de progreso; null = el primario. */
    final Integer colorProgreso;
    /** Color con el que se pinta un icono de línea (los de la app, negros); null = sus colores. */
    final Integer tinteIcono;
    /** Botón aparte, encima de los otros dos, con su icono (p. ej. «Bloquear»), o null. */
    final String textoExtra;
    final Integer iconoExtra;
    final Runnable extra;

    private Tarjeta(Builder b) {
        clave = b.clave;
        titulo = b.titulo;
        cifra = b.cifra;
        cifraBellotas = b.cifraBellotas;
        cifraXp = b.cifraXp;
        botonesBellota = b.botonesBellota;
        detalle = b.detalle;
        progreso = b.progreso;
        textoSecundario = b.textoSecundario;
        secundaria = b.secundaria;
        textoPrincipal = b.textoPrincipal;
        principal = b.principal;
        principalActivo = b.principalActivo;
        alPulsar = b.alPulsar;
        tarro = b.tarro;
        tarroBloqueado = b.tarroBloqueado;
        tarroDescripcion = b.tarroDescripcion;
        tarroEstilo = b.tarroEstilo;
        alTocarTarro = b.alTocarTarro;
        ardilla = b.ardilla;
        icono = b.icono;
        fondoIcono = b.fondoIcono;
        colorProgreso = b.colorProgreso;
        tinteIcono = b.tinteIcono;
        textoExtra = b.textoExtra;
        iconoExtra = b.iconoExtra;
        extra = b.extra;
    }

    static Builder de(String clave, String titulo) {
        return new Builder(clave, titulo);
    }

    /** Igualdad del contenido visible (las acciones no cuentan), para que DiffUtil anime solo lo que cambia. */
    boolean mismoContenido(Tarjeta o) {
        return Objects.equals(titulo, o.titulo) && Objects.equals(cifra, o.cifra)
                && cifraBellotas == o.cifraBellotas && cifraXp == o.cifraXp && botonesBellota == o.botonesBellota && Objects.equals(detalle, o.detalle)
                && Objects.equals(progreso, o.progreso) && Objects.equals(textoSecundario, o.textoSecundario)
                && Objects.equals(textoPrincipal, o.textoPrincipal) && principalActivo == o.principalActivo
                && Objects.equals(tarro, o.tarro) && tarroBloqueado == o.tarroBloqueado
                && Objects.equals(tarroDescripcion, o.tarroDescripcion)
                && Objects.equals(tarroEstilo, o.tarroEstilo) && Objects.equals(ardilla, o.ardilla)
                && Objects.equals(icono, o.icono) && Objects.equals(fondoIcono, o.fondoIcono)
                && Objects.equals(colorProgreso, o.colorProgreso) && Objects.equals(tinteIcono, o.tinteIcono)
                && Objects.equals(textoExtra, o.textoExtra) && Objects.equals(iconoExtra, o.iconoExtra);
    }

    static final class Builder {
        private final String clave;
        private final String titulo;
        private String textoExtra;
        private Integer iconoExtra;
        private Runnable extra;
        private String cifra;
        private boolean cifraBellotas;
        private boolean cifraXp;
        private boolean botonesBellota;
        private String detalle;
        private Integer progreso;
        private String textoSecundario;
        private Runnable secundaria;
        private String textoPrincipal;
        private Runnable principal;
        private boolean principalActivo = true;
        private Runnable alPulsar;
        private Integer tarro;
        private boolean tarroBloqueado;
        private String tarroDescripcion;
        private String tarroEstilo;
        private Integer icono;
        private Integer fondoIcono;
        private Integer colorProgreso;
        private Integer tinteIcono;
        private Runnable alTocarTarro;
        private String ardilla;

        private Builder(String clave, String titulo) {
            this.clave = clave;
            this.titulo = titulo;
        }

        /** Una cifra que son bellotas («+5», «40 / 100»): sale con el logo de la bellota. */
        Builder cifraBellotas(String c) {
            cifraBellotas = true;
            return cifra(c);
        }

        Builder cifraXp(String c) {
            cifraXp = true;
            return cifra(c);
        }

        /** Los botones de la tarjeta mueven bellotas: llevan el logo. */
        Builder botonesBellota() {
            botonesBellota = true;
            return this;
        }

        Builder cifra(String c) {
            cifra = c;
            return this;
        }

        Builder detalle(String d) {
            detalle = d;
            return this;
        }

        Builder progreso(Integer p) {
            progreso = p;
            return this;
        }

        Builder secundaria(String texto, Runnable accion) {
            textoSecundario = texto;
            secundaria = accion;
            return this;
        }

        Builder principal(String texto, Runnable accion, boolean activo) {
            textoPrincipal = texto;
            principal = accion;
            principalActivo = activo;
            return this;
        }

        Builder alPulsar(Runnable accion) {
            alPulsar = accion;
            return this;
        }

        /** El dibujo y el color del tarro que ha elegido el hijo (el icono de la hucha). */
        Builder estiloTarro(String icono) {
            tarroEstilo = icono;
            return this;
        }

        Builder tarro(int porcentaje, boolean bloqueado, String descripcion, Runnable alTocar) {
            tarro = porcentaje;
            tarroBloqueado = bloqueado;
            tarroDescripcion = descripcion;
            alTocarTarro = alTocar;
            return this;
        }

        Builder icono(int dibujo) {
            icono = dibujo;
            return this;
        }

        /** Icono de línea pintado de un color (recurso de color). */
        Builder iconoTenido(int dibujo, int color) {
            icono = dibujo;
            tinteIcono = color;
            return this;
        }

        /** Icono sobre un fondo propio (el sobre del presupuesto). */
        Builder icono(int dibujo, int fondo) {
            icono = dibujo;
            fondoIcono = fondo;
            return this;
        }

        Builder progreso(Integer p, int color) {
            progreso = p;
            colorProgreso = color;
            return this;
        }

        /** Botón aparte con icono, encima de los otros dos. */
        Builder extra(String texto, int icono, Runnable accion) {
            textoExtra = texto;
            iconoExtra = icono;
            extra = accion;
            return this;
        }

        Builder ardilla(String texto) {
            ardilla = texto;
            return this;
        }

        Tarjeta crear() {
            return new Tarjeta(this);
        }
    }
}
