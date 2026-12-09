package edu.unam.talleres.modelo;

import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Version;

@Entity
public class Taller {

    private static final int DIAS_PARA_CIERRA_PRONTO = 5;

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "taller_seq")
    @SequenceGenerator(name = "taller_seq", sequenceName = "taller_seq", allocationSize = 1)
    private Long id;

    @Column(length = 100, nullable = false)
    private String nombre;

    @Column(nullable = false)
    private LocalDate fecha;

    @Column(nullable = false)
    private LocalDate fechaAlta;

    @Column(nullable = false)
    private LocalDate fechaLimiteInscripcion;

    private int cupo;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    private EstadoTaller estado;

    @Version
    private long version;

    protected Taller() {
    }

    public Taller(String nombre, LocalDate fecha, LocalDate fechaLimiteInscripcion, int cupo,
            LocalDate fechaDeAlta) {
        // UC-001 BR-001: el nombre, la fecha de inicio, la fecha límite de inscripción y el cupo son obligatorios.
        if (nombre == null || nombre.isBlank()) {
            throw new TallerException("El nombre es obligatorio.");
        }
        // UC-001 BR-004: el nombre admite hasta 100 caracteres, sin contar los espacios de los extremos.
        if (nombre.strip().length() > 100) {
            throw new TallerException("El nombre admite hasta 100 caracteres.");
        }
        if (fecha == null) {
            throw new TallerException("La fecha de inicio es obligatoria.");
        }
        if (fechaLimiteInscripcion == null) {
            throw new TallerException("La fecha límite de inscripción es obligatoria.");
        }
        // UC-001 BR-001: fecha de alta < fecha límite de inscripción <= fecha de inicio.
        if (!fecha.isAfter(fechaDeAlta)) {
            throw new TallerException("La fecha de inicio debe ser posterior a la fecha de alta.");
        }
        if (!fechaLimiteInscripcion.isAfter(fechaDeAlta)) {
            throw new TallerException("La fecha límite de inscripción debe ser posterior a la fecha de alta.");
        }
        if (fechaLimiteInscripcion.isAfter(fecha)) {
            throw new TallerException("La fecha límite de inscripción no puede ser posterior a la fecha de inicio.");
        }
        // UC-001 BR-002: el cupo es un entero mayor que cero y menor o igual a cien.
        if (cupo < 1 || cupo > 100) {
            throw new TallerException("El cupo debe ser un número entero mayor que cero y menor o igual a cien.");
        }
        this.nombre = nombre.strip();
        this.fecha = fecha;
        // UC-001 postcondición: el taller registra como fecha de alta la fecha actual del sistema.
        this.fechaAlta = fechaDeAlta;
        this.fechaLimiteInscripcion = fechaLimiteInscripcion;
        this.cupo = cupo;
        // UC-001 BR-003: el taller nace con el estado abierto.
        this.estado = EstadoTaller.ABIERTO;
    }

    // UC-006 BR-001: la edición corrige solo el nombre, la fecha de inicio, la fecha límite de
    // inscripción y el cupo; la fecha de alta y el estado del taller no se editan.
    // UC-006 BR-002: al guardar se vuelven a validar las reglas del alta (UC-001 BR-001 y BR-002)
    // contra la fecha de alta guardada, que no cambia. El nombre admite hasta 100 caracteres.
    // UC-006 BR-004: la edición no toca las inscripciones del taller.
    // UC-006 BR-005: la fecha límite puede quedar en el pasado si sigue siendo posterior a la
    // fecha de alta; el estado del taller no cambia.
    public void editar(String nombre, LocalDate fecha, LocalDate fechaLimiteInscripcion, int cupo,
            long vigentes) {
        // UC-006 BR-003: el cupo no puede quedar por debajo de la cantidad de inscripciones
        // vigentes del taller; las canceladas no cuentan.
        if (cupo < vigentes) {
            throw new TallerException("El cupo no puede ser menor que la cantidad de inscripciones vigentes.");
        }
        if (nombre == null || nombre.isBlank()) {
            throw new TallerException("El nombre es obligatorio.");
        }
        if (nombre.strip().length() > 100) {
            throw new TallerException("El nombre admite hasta 100 caracteres.");
        }
        if (fecha == null) {
            throw new TallerException("La fecha de inicio es obligatoria.");
        }
        if (fechaLimiteInscripcion == null) {
            throw new TallerException("La fecha límite de inscripción es obligatoria.");
        }
        if (!fecha.isAfter(fechaAlta)) {
            throw new TallerException("La fecha de inicio debe ser posterior a la fecha de alta.");
        }
        if (!fechaLimiteInscripcion.isAfter(fechaAlta)) {
            throw new TallerException("La fecha límite de inscripción debe ser posterior a la fecha de alta.");
        }
        if (fechaLimiteInscripcion.isAfter(fecha)) {
            throw new TallerException("La fecha límite de inscripción no puede ser posterior a la fecha de inicio.");
        }
        if (cupo < 1 || cupo > 100) {
            throw new TallerException("El cupo debe ser un número entero mayor que cero y menor o igual a cien.");
        }
        this.nombre = nombre.strip();
        this.fecha = fecha;
        this.fechaLimiteInscripcion = fechaLimiteInscripcion;
        this.cupo = cupo;
    }

    public Long getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    public LocalDate getFechaAlta() {
        return fechaAlta;
    }

    public LocalDate getFechaLimiteInscripcion() {
        return fechaLimiteInscripcion;
    }

    public int getCupo() {
        return cupo;
    }

    public EstadoTaller getEstado() {
        return estado;
    }

    public long getVersion() {
        return version;
    }

    // UC-002 BR-005: la inscripción está abierta si el taller está abierto y la fecha actual
    // no supera la fecha límite de inscripción, inclusive.
    // UC-005 BR-004: un taller cerrado no recibe inscripciones.
    // UC-007 BR-001: el resumen usa esta misma condición de inscripción abierta.
    public boolean inscripcionAbierta(LocalDate fechaActual) {
        return estado == EstadoTaller.ABIERTO && !fechaActual.isAfter(fechaLimiteInscripcion);
    }

    // UC-007 BR-002: cierra pronto si la inscripción está abierta y de la fecha actual a la fecha
    // límite hay entre 0 y 5 días.
    public boolean cierraPronto(LocalDate fechaActual) {
        return inscripcionAbierta(fechaActual)
                && !fechaLimiteInscripcion.isAfter(fechaActual.plusDays(DIAS_PARA_CIERRA_PRONTO));
    }

    // UC-007 BR-003: un único valor por taller: cierra pronto, abierto o cerrado (por el bedel o
    // por fecha límite vencida).
    public SituacionTaller situacion(LocalDate fechaActual) {
        if (cierraPronto(fechaActual)) {
            return SituacionTaller.CIERRA_PRONTO;
        }
        return inscripcionAbierta(fechaActual) ? SituacionTaller.ABIERTO : SituacionTaller.CERRADO;
    }

    // UC-002 BR-005 (A6): si venció la fecha límite o el bedel cerró la inscripción, no se inscribe.
    public void controlarInscripcionAbierta(LocalDate fechaActual) {
        if (!inscripcionAbierta(fechaActual)) {
            throw new InscripcionException("La inscripción al taller ya cerró.");
        }
    }

    // UC-005 BR-002: solo se cierra la inscripción de un taller con la inscripción abierta.
    // UC-005 BR-003: el cierre solo cambia el estado del taller; no modifica sus inscripciones.
    // UC-005 BR-004: el taller cerrado no vuelve a abrirse; no hay operación para reabrirlo.
    public void cerrar(LocalDate fechaActual) {
        if (!inscripcionAbierta(fechaActual)) {
            throw new TallerException("El taller ya no tiene la inscripción abierta.");
        }
        this.estado = EstadoTaller.CERRADO;
    }

    public Inscripcion inscribir(String nombre, String documento, long vigentes, boolean duplicado) {
        // UC-002 BR-002: no se inscribe si las inscripciones vigentes ya cubren el cupo.
        if (vigentes >= this.cupo) {
            throw new InscripcionException("El taller ya no tiene lugar.");
        }
        // UC-002 BR-003: la misma persona no queda dos veces vigente en el mismo taller.
        if (duplicado) {
            throw new InscripcionException("La persona ya está inscripta en el taller.");
        }
        return new Inscripcion(this, nombre, documento);
    }
}
