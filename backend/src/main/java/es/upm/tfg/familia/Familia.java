package es.upm.tfg.familia;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "familia")
public class Familia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String nombre;

    private String nombreMoneda = "bellotas";

    /** Cuántas monedas equivalen a 1 euro (RF-35). */
    private Integer monedasPorEuro = 10;

    /** Premio semanal de una hucha bloqueada, en puntos básicos (100 = 1 % por semana, RF-20). */
    private Integer bloqueoPbSemanal = 100;

    /** Días que espera un deseo de la lista antes de poder comprarlo (V13, de 1 a 7). */
    private Integer diasEsperaDeseos = 2;

    /** Bellotas que pagan los padres por cada logro del hijo, además de la experiencia (V27; 0 = ninguna). */
    private Integer bellotasPorLogro = 0;

    /** Zona en la que se calcula "hoy" para las tareas y "esta semana" para el resumen. */
    private String zonaHoraria = "Europe/Madrid";

    @Column(updatable = false)
    private Instant creadaEn = Instant.now();

    protected Familia() {
    }

    public Familia(String nombre) {
        this.nombre = nombre;
    }

    public Long getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getNombreMoneda() {
        return nombreMoneda;
    }

    public void setNombreMoneda(String nombreMoneda) {
        this.nombreMoneda = nombreMoneda;
    }

    public Integer getMonedasPorEuro() {
        return monedasPorEuro;
    }

    public void setMonedasPorEuro(Integer monedasPorEuro) {
        this.monedasPorEuro = monedasPorEuro;
    }

    public int getBloqueoPbSemanal() {
        return bloqueoPbSemanal;
    }

    public void setBloqueoPbSemanal(Integer bloqueoPbSemanal) {
        this.bloqueoPbSemanal = bloqueoPbSemanal;
    }

    public int getDiasEsperaDeseos() {
        return diasEsperaDeseos;
    }

    public void setDiasEsperaDeseos(Integer diasEsperaDeseos) {
        this.diasEsperaDeseos = diasEsperaDeseos;
    }

    public int getBellotasPorLogro() {
        return bellotasPorLogro;
    }

    public void setBellotasPorLogro(Integer bellotasPorLogro) {
        this.bellotasPorLogro = bellotasPorLogro;
    }

    public String getZonaHoraria() {
        return zonaHoraria;
    }

    public Instant getCreadaEn() {
        return creadaEn;
    }
}
