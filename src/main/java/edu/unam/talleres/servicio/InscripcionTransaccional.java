package edu.unam.talleres.servicio;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import edu.unam.talleres.dto.TallerOpcion;
import edu.unam.talleres.modelo.EstadoInscripcion;
import edu.unam.talleres.modelo.InscripcionException;
import edu.unam.talleres.modelo.Taller;
import edu.unam.talleres.repositorio.InscripcionRepository;
import edu.unam.talleres.repositorio.TallerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Caso de uso de inscripción, con la transacción (ADR-001).
 *
 * No conoce la excepción de Spring de persistencia: si la transacción no puede
 * confirmar, la deja salir y la traduce el bean de fachada (ADR-009).
 */
@Service
public class InscripcionTransaccional {

    private final TallerRepository talleres;

    private final InscripcionRepository inscripciones;

    private final Clock reloj;

    public InscripcionTransaccional(TallerRepository talleres, InscripcionRepository inscripciones, Clock reloj) {
        this.talleres = talleres;
        this.inscripciones = inscripciones;
        this.reloj = reloj;
    }

    @Transactional(readOnly = true)
    public List<TallerOpcion> talleres() {
        LocalDate hoy = LocalDate.now(reloj);
        // UC-002 BR-005: solo se ofrecen los talleres con la inscripción abierta.
        return talleres.findAllByOrderByIdAsc().stream()
                .filter(taller -> taller.inscripcionAbierta(hoy))
                .map(taller -> new TallerOpcion(taller.getId(), taller.getNombre()))
                .toList();
    }

    @Transactional
    public void inscribir(Long tallerId, String nombre, String documento) {
        // UC-002 BR-001: el taller es obligatorio.
        if (tallerId == null) {
            throw new InscripcionException("El taller es obligatorio.");
        }
        Taller taller = talleres.buscarParaInscribir(tallerId)
                .orElseThrow(() -> new InscripcionException("El taller elegido no es válido."));
        taller.controlarInscripcionAbierta(LocalDate.now(reloj));
        String documentoLimpio = documento == null ? "" : documento.strip();
        long vigentes = inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.VIGENTE);
        boolean duplicado = !documentoLimpio.isEmpty() && inscripciones
                .existsByTallerAndDocumentoAndEstado(taller, documentoLimpio, EstadoInscripcion.VIGENTE);
        inscripciones.save(taller.inscribir(nombre, documentoLimpio, vigentes, duplicado));
    }
}
