package edu.unam.talleres.servicio;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import edu.unam.talleres.dto.ResumenTalleres;
import edu.unam.talleres.dto.TallerResumen;
import edu.unam.talleres.modelo.EstadoInscripcion;
import edu.unam.talleres.modelo.Inscripcion;
import edu.unam.talleres.modelo.Taller;
import edu.unam.talleres.repositorio.InscripcionRepository;
import edu.unam.talleres.repositorio.TallerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ResumenService {

    private static final DateTimeFormatter FORMATO_DE_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final TallerRepository talleres;

    private final InscripcionRepository inscripciones;

    private final Clock reloj;

    public ResumenService(TallerRepository talleres, InscripcionRepository inscripciones, Clock reloj) {
        this.talleres = talleres;
        this.inscripciones = inscripciones;
        this.reloj = reloj;
    }

    // UC-007 BR-007: la consulta no modifica talleres ni inscripciones.
    @Transactional(readOnly = true)
    public ResumenTalleres resumen() {
        LocalDate hoy = LocalDate.now(reloj);
        // UC-007 BR-005: la tabla muestra todos los talleres: primero los de inscripción abierta y
        // después los cerrados, cada grupo por fecha límite ascendente. El ordenamiento es estable,
        // así que con la misma fecha límite queda el orden de alta.
        List<Taller> ordenados = talleres.findAllByOrderByIdAsc().stream()
                .sorted(Comparator.<Taller, Boolean>comparing(taller -> !taller.inscripcionAbierta(hoy))
                        .thenComparing(Taller::getFechaLimiteInscripcion))
                .toList();
        // Los talleres ya están cargados: agrupar por taller no dispara consultas nuevas.
        Map<Taller, Long> vigentes = inscripciones.findByEstadoOrderByIdAsc(EstadoInscripcion.VIGENTE).stream()
                .collect(Collectors.groupingBy(Inscripcion::getTaller, Collectors.counting()));
        // UC-007 BR-004: los talleres abiertos incluyen los que cierran pronto; los inscriptos
        // vigentes son los de todos los talleres, cualquiera sea su estado.
        return new ResumenTalleres(
                ordenados.stream().filter(taller -> taller.inscripcionAbierta(hoy)).count(),
                vigentes.values().stream().mapToLong(Long::longValue).sum(),
                ordenados.stream().filter(taller -> taller.cierraPronto(hoy)).count(),
                ordenados.stream()
                        .map(taller -> fila(taller, vigentes.getOrDefault(taller, 0L), hoy))
                        .toList());
    }

    // UC-007 BR-006: fecha límite como dd/mm/aaaa y cupo como "vigentes / cupo".
    private TallerResumen fila(Taller taller, long vigentes, LocalDate hoy) {
        String fechaLimite = taller.getFechaLimiteInscripcion().format(FORMATO_DE_FECHA);
        String cupo = vigentes + " / " + taller.getCupo();
        return switch (taller.situacion(hoy)) {
            case ABIERTO -> new TallerResumen(taller.getNombre(), fechaLimite, cupo, "Abierto", "estado-abierto");
            case CIERRA_PRONTO ->
                new TallerResumen(taller.getNombre(), fechaLimite, cupo, "Cierra pronto", "estado-pronto");
            case CERRADO -> new TallerResumen(taller.getNombre(), fechaLimite, cupo, "Cerrado", "estado-cerrado");
        };
    }
}
