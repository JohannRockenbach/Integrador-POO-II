package edu.unam.talleres.servicio;

import java.util.List;

import edu.unam.talleres.dto.TallerOpcion;
import edu.unam.talleres.modelo.ConflictoConcurrenciaException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;

/**
 * Fachada del caso de uso de inscripción.
 *
 * No declara transacción: la transacción vive en {@link InscripcionTransaccional}
 * y el conflicto de versión se detecta al volver de ella. Por eso la traducción a
 * la excepción del dominio ocurre acá (ADR-009).
 */
@Service
public class InscripcionService {

    private final InscripcionTransaccional transaccional;

    public InscripcionService(InscripcionTransaccional transaccional) {
        this.transaccional = transaccional;
    }

    public List<TallerOpcion> talleres() {
        return transaccional.talleres();
    }

    public void inscribir(Long tallerId, String nombre, String documento) {
        try {
            transaccional.inscribir(tallerId, nombre, documento);
        } catch (ObjectOptimisticLockingFailureException ex) {
            // UC-002 A4: otro movimiento cambió el taller y esta inscripción no quedó hecha.
            throw new ConflictoConcurrenciaException("El taller cambió y la inscripción no quedó hecha.");
        }
    }
}
