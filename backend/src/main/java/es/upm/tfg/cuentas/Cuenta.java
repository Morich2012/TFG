package es.upm.tfg.cuentas;

import java.time.Instant;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Monedero, hucha o banco de la familia. El saldo es de solo lectura para Java: lo mantiene el
 * disparador {@code movimiento_saldos} de la base de datos al insertar cada movimiento.
 * Las huchas (RF-18) usan además meta, fecha objetivo, bloqueo e icono.
 */
@Entity
@Table(name = "cuenta")
public class Cuenta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(updatable = false)
    private Long familiaId;

    @Enumerated(EnumType.STRING)
    @Column(updatable = false)
    private TipoCuenta tipo;

    @Column(updatable = false)
    private Long titularId;

    private String nombre;

    @Column(insertable = false, updatable = false)
    private Long saldo;

    private Long meta;

    private LocalDate fechaObjetivo;

    private LocalDate bloqueadaHasta;
    /** Puntos básicos totales del premio por esperar (RF-20): los semanales por las semanas. */
    private Integer bonificacionBloqueoPb;
    /** Monedas que cobrará al llegar {@code bloqueadaHasta}, fijadas al bloquear (V10). */
    private Long bonificacionPrometida;

    private String icono;
    /** Causa de una hucha solidaria (V12); null en las demás. */
    private String causa;

    @Column(updatable = false)
    private Instant creadaEn = Instant.now();

    private Instant cerradaEn;

    protected Cuenta() {
    }

    Cuenta(long familiaId, TipoCuenta tipo, Long titularId, String nombre) {
        this.familiaId = familiaId;
        this.tipo = tipo;
        this.titularId = titularId;
        this.nombre = nombre;
    }

    static Cuenta hucha(long familiaId, long titularId, String nombre, long meta, LocalDate fechaObjetivo,
            String icono, String causa) {
        Cuenta c = new Cuenta(familiaId, TipoCuenta.HUCHA, titularId, nombre);
        c.causa = causa;
        c.meta = meta;
        c.fechaObjetivo = fechaObjetivo;
        c.icono = icono;
        return c;
    }

    void setNombre(String nombre) {
        this.nombre = nombre;
    }

    void setMeta(Long meta) {
        this.meta = meta;
    }

    void setFechaObjetivo(LocalDate fechaObjetivo) {
        this.fechaObjetivo = fechaObjetivo;
    }

    void setIcono(String icono) {
        this.icono = icono;
    }

    void bloquear(LocalDate hasta, int pb, long prometida) {
        this.bloqueadaHasta = hasta;
        this.bonificacionBloqueoPb = pb;
        this.bonificacionPrometida = prometida;
    }

    void desbloquear() {
        this.bloqueadaHasta = null;
        this.bonificacionBloqueoPb = null;
        this.bonificacionPrometida = null;
    }

    void cerrar() {
        this.cerradaEn = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Long getFamiliaId() {
        return familiaId;
    }

    public TipoCuenta getTipo() {
        return tipo;
    }

    public Long getTitularId() {
        return titularId;
    }

    public String getNombre() {
        return nombre;
    }

    public Long getSaldo() {
        return saldo;
    }

    public String getCausa() {
        return causa;
    }

    public Long getMeta() {
        return meta;
    }

    public LocalDate getBloqueadaHasta() {
        return bloqueadaHasta;
    }

    public Long getBonificacionPrometida() {
        return bonificacionPrometida;
    }

    public Instant getCerradaEn() {
        return cerradaEn;
    }
}
