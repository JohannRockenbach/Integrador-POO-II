package edu.unam.talleres.servicio;

import java.util.List;

import edu.unam.talleres.dto.TallerOpcion;
import edu.unam.talleres.modelo.ConflictoConcurrenciaException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;

/**
 * Fachada del caso de uso del cierre de la inscripción.
 *
 * No declara transacción: la transacción vive en {@link CierreTransaccional}
 * y el conflicto de versión se detecta al volver de ella. Por eso la traducción a
 * la excepción del dominio ocurre acá (ADR-009).
 */
@Service
public class CierreService {

    private final CierreTransaccional transaccional;

    public CierreService(CierreTransaccional transaccional) {
        this.transaccional = transaccional;
    }

    public List<TallerOpcion> talleres() {
        return transaccional.talleres();
    }

    public void cerrar(Long tallerId) {
        try {
            transaccional.cerrar(tallerId);
        } catch (ObjectOptimisticLockingFailureException ex) {
            // UC-005 A3: otro movimiento cambió el taller y el cierre no quedó hecho.
            throw new ConflictoConcurrenciaException("El taller cambió y el cierre no quedó hecho.");
        }
    }
}
