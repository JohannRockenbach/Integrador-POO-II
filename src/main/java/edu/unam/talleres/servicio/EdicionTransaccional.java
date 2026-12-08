package edu.unam.talleres.servicio;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import edu.unam.talleres.dto.DatosEdicionTaller;
import edu.unam.talleres.dto.TallerEdicionOpcion;
import edu.unam.talleres.modelo.ConflictoConcurrenciaException;
import edu.unam.talleres.modelo.EstadoInscripcion;
import edu.unam.talleres.modelo.EstadoTaller;
import edu.unam.talleres.modelo.Taller;
import edu.unam.talleres.modelo.TallerException;
import edu.unam.talleres.repositorio.InscripcionRepository;
import edu.unam.talleres.repositorio.TallerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Caso de uso de la edición de un taller, con la transacción (ADR-001).
 *
 * No conoce la excepción de Spring de persistencia: si la transacción no puede
 * confirmar, la deja salir y la traduce el bean de fachada (ADR-009).
 */
@Service
public class EdicionTransaccional {

    private final TallerRepository talleres;

    private final InscripcionRepository inscripciones;

    public EdicionTransaccional(TallerRepository talleres, InscripcionRepository inscripciones) {
        this.talleres = talleres;
        this.inscripciones = inscripciones;
    }

    @Transactional(readOnly = true)
    public List<TallerEdicionOpcion> talleres() {
        // UC-006 paso 2: se muestran todos los talleres, abiertos y cerrados, con su nombre y su estado.
        return talleres.findAllByOrderByIdAsc().stream()
                .map(taller -> new TallerEdicionOpcion(taller.getId(), taller.getNombre(), estado(taller)))
                .toList();
    }

    @Transactional(readOnly = true)
    public Optional<DatosEdicionTaller> datos(Long tallerId) {
        return talleres.findById(tallerId).map(taller -> new DatosEdicionTaller(taller.getNombre(),
                taller.getFecha(), taller.getFechaLimiteInscripcion(), taller.getCupo(), taller.getVersion()));
    }

    @Transactional
    public void editar(Long tallerId, long version, String nombre, LocalDate fecha,
            LocalDate fechaLimiteInscripcion, int cupo) {
        Taller taller = talleres.findById(tallerId)
                .orElseThrow(() -> new TallerException("El taller elegido no es válido."));
        // UC-006 A3: si el taller cambió desde que se abrió el formulario, la edición no se hace.
        if (taller.getVersion() != version) {
            throw new ConflictoConcurrenciaException("El taller cambió y la edición no quedó hecha.");
        }
        // UC-006 BR-003: el cupo no puede quedar por debajo de la cantidad de inscripciones
        // vigentes del taller; las canceladas no cuentan.
        long vigentes = inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.VIGENTE);
        if (cupo < vigentes) {
            throw new TallerException("El cupo no puede ser menor que la cantidad de inscripciones vigentes.");
        }
        taller.editar(nombre, fecha, fechaLimiteInscripcion, cupo);
    }

    private String estado(Taller taller) {
        return taller.getEstado() == EstadoTaller.ABIERTO ? "Abierto" : "Cerrado";
    }
}
