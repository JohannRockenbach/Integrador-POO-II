package edu.unam.talleres.servicio;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import edu.unam.talleres.dto.TallerOpcion;
import edu.unam.talleres.modelo.Taller;
import edu.unam.talleres.modelo.TallerException;
import edu.unam.talleres.repositorio.TallerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Caso de uso del cierre de la inscripción, con la transacción (ADR-001).
 *
 * No conoce la excepción de Spring de persistencia: si la transacción no puede
 * confirmar, la deja salir y la traduce el bean de fachada (ADR-009).
 */
@Service
public class CierreTransaccional {

    private final TallerRepository talleres;

    private final Clock reloj;

    public CierreTransaccional(TallerRepository talleres, Clock reloj) {
        this.talleres = talleres;
        this.reloj = reloj;
    }

    @Transactional(readOnly = true)
    public List<TallerOpcion> talleres() {
        LocalDate hoy = LocalDate.now(reloj);
        // UC-005 BR-002: solo se ofrecen los talleres con la inscripción abierta.
        return talleres.findAllByOrderByIdAsc().stream()
                .filter(taller -> taller.inscripcionAbierta(hoy))
                .map(taller -> new TallerOpcion(taller.getId(), taller.getNombre()))
                .toList();
    }

    // UC-005 BR-001: se cierra la inscripción de un solo taller por vez.
    @Transactional
    public void cerrar(Long tallerId) {
        Taller taller = talleres.findById(tallerId)
                .orElseThrow(() -> new TallerException("El taller elegido no es válido."));
        // El cambio de estado se confirma contra la versión leída (ADR-003).
        taller.cerrar(LocalDate.now(reloj));
    }
}
