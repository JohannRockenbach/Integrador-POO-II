package edu.unam.talleres.repositorio;

import java.util.List;

import edu.unam.talleres.alta.Taller;
import edu.unam.talleres.modelo.Inscripcion;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InscripcionRepository extends JpaRepository<Inscripcion, Long> {

    long countByTallerAndEstado(Taller taller, String estado);

    boolean existsByTallerAndDocumentoAndEstado(Taller taller, String documento, String estado);

    List<Inscripcion> findByTallerAndEstadoOrderByIdAsc(Taller taller, String estado);

    List<Inscripcion> findByEstadoOrderByIdAsc(String estado);
}
