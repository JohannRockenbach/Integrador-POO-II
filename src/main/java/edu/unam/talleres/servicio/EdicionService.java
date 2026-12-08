package edu.unam.talleres.servicio;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import edu.unam.talleres.dto.DatosEdicionTaller;
import edu.unam.talleres.dto.TallerEdicionOpcion;
import edu.unam.talleres.modelo.ConflictoConcurrenciaException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;

/**
 * Fachada del caso de uso de la edición de un taller.
 *
 * No declara transacción: la transacción vive en {@link EdicionTransaccional}
 * y el conflicto de versión se detecta al volver de ella. Por eso la traducción a
 * la excepción del dominio ocurre acá (ADR-009).
 */
@Service
public class EdicionService {

    private final EdicionTransaccional transaccional;

    public EdicionService(EdicionTransaccional transaccional) {
        this.transaccional = transaccional;
    }

    public List<TallerEdicionOpcion> talleres() {
        return transaccional.talleres();
    }

    public Optional<DatosEdicionTaller> datos(Long tallerId) {
        return transaccional.datos(tallerId);
    }

    public void editar(Long tallerId, long version, String nombre, LocalDate fecha,
            LocalDate fechaLimiteInscripcion, int cupo) {
        try {
            transaccional.editar(tallerId, version, nombre, fecha, fechaLimiteInscripcion, cupo);
        } catch (ObjectOptimisticLockingFailureException ex) {
            // UC-006 A3: otro movimiento cambió el taller y la edición no quedó hecha.
            throw new ConflictoConcurrenciaException("El taller cambió y la edición no quedó hecha.");
        }
    }
}
