package edu.unam.talleres.servicio;

import java.util.List;

import edu.unam.talleres.dto.InscripcionOpcion;
import edu.unam.talleres.modelo.ConflictoConcurrenciaException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;

/**
 * Fachada del caso de uso de cancelación.
 *
 * No declara transacción: la transacción vive en {@link CancelacionTransaccional}
 * y el conflicto de versión se detecta al volver de ella. Por eso la traducción a
 * la excepción del dominio ocurre acá (ADR-009).
 */
@Service
public class CancelacionService {

    private final CancelacionTransaccional transaccional;

    public CancelacionService(CancelacionTransaccional transaccional) {
        this.transaccional = transaccional;
    }

    public List<InscripcionOpcion> vigentes() {
        return transaccional.vigentes();
    }

    public void cancelar(Long inscripcionId) {
        try {
            transaccional.cancelar(inscripcionId);
        } catch (ObjectOptimisticLockingFailureException ex) {
            // UC-003 A1: otro movimiento cambió el taller y la cancelación no se confirmó.
            throw new ConflictoConcurrenciaException("La inscripción ya no está vigente.");
        }
    }
}
