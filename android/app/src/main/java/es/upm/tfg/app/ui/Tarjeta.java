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

    private Tarjeta(Builder b) {
        clave = b.clave;
        titulo = b.titulo;
        cifra = b.cifra;
        detalle = b.detalle;
        progreso = b.progreso;
        textoSecundario = b.textoSecundario;
        secundaria = b.secundaria;
        textoPrincipal = b.textoPrincipal;
        principal = b.principal;
        principalActivo = b.principalActivo;
        alPulsar = b.alPulsar;
    }

    static Builder de(String clave, String titulo) {
        return new Builder(clave, titulo);
    }

    /** Igualdad del contenido visible (las acciones no cuentan), para que DiffUtil anime solo lo que cambia. */
    boolean mismoContenido(Tarjeta o) {
        return Objects.equals(titulo, o.titulo) && Objects.equals(cifra, o.cifra) && Objects.equals(detalle, o.detalle)
                && Objects.equals(progreso, o.progreso) && Objects.equals(textoSecundario, o.textoSecundario)
                && Objects.equals(textoPrincipal, o.textoPrincipal) && principalActivo == o.principalActivo;
    }

    static final class Builder {
        private final String clave;
        private final String titulo;
        private String cifra;
        private String detalle;
        private Integer progreso;
        private String textoSecundario;
        private Runnable secundaria;
        private String textoPrincipal;
        private Runnable principal;
        private boolean principalActivo = true;
        private Runnable alPulsar;

        private Builder(String clave, String titulo) {
            this.clave = clave;
            this.titulo = titulo;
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

        Tarjeta crear() {
            return new Tarjeta(this);
        }
    }
}
