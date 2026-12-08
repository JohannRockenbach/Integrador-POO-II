package edu.unam.talleres;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import edu.unam.talleres.modelo.ConflictoConcurrenciaException;
import edu.unam.talleres.modelo.EstadoInscripcion;
import edu.unam.talleres.modelo.Taller;
import edu.unam.talleres.repositorio.InscripcionRepository;
import edu.unam.talleres.repositorio.TallerRepository;
import edu.unam.talleres.servicio.InscripcionService;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.context.annotation.Import;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Provoca el conflicto de concurrencia de verdad: dos transacciones completas,
 * en dos hilos y sin mocks, sobre el mismo taller (ADR-003 y ADR-008).
 * Una prueba que simula el conflicto pasaría aunque la traducción estuviera mal.
 */
@SpringBootTest
@Import(RelojFijo.class)
class ConcurrenciaInscripcionTest {

    private static final int INTENTOS = 5;

    @Autowired
    private InscripcionService servicio;

    @Autowired
    private TallerRepository talleres;

    @Autowired
    private InscripcionRepository inscripciones;

    @BeforeEach
    void limpiarDatos() {
        inscripciones.deleteAll();
        talleres.deleteAll();
    }

    @UseCase(id = "UC-002", scenario = "A4: Otro movimiento cambió el taller", businessRules = { "BR-002" })
    @Test
    void dosInscripcionesSimultaneasSobreElMismoTallerNoConfirmanLasDos() throws Exception {
        int conflictos = 0;
        int exitos = 0;

        for (int intento = 0; intento < INTENTOS; intento++) {
            Taller taller = talleres.saveAndFlush(
                    new Taller("Cerámica " + intento, RelojFijo.HOY.plusDays(10), RelojFijo.HOY.plusDays(5), 10, RelojFijo.HOY));

            List<Throwable> fallos = new ArrayList<>();
            int confirmadas = inscribirEnParalelo(taller, fallos);

            // Con cupo de sobra, la única razón para fallar es la versión del taller.
            assertThat(confirmadas + fallos.size()).isEqualTo(2);
            assertThat(fallos).allSatisfy(fallo ->
                    assertThat(fallo)
                            .isInstanceOf(ConflictoConcurrenciaException.class)
                            .hasMessage("El taller cambió y la inscripción no quedó hecha."));

            exitos += confirmadas;
            conflictos += fallos.size();

            assertThat(inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.VIGENTE))
                    .isEqualTo(confirmadas);
        }

        assertThat(conflictos)
                .as("dos transacciones que leen la misma versión no pueden confirmar las dos")
                .isPositive();
        assertThat(exitos + conflictos).isEqualTo(INTENTOS * 2);
    }

    /** Corre las dos inscripciones en dos hilos, arrancando a la vez, y devuelve cuántas confirmaron. */
    private int inscribirEnParalelo(Taller taller, List<Throwable> fallos) throws Exception {
        CyclicBarrier salida = new CyclicBarrier(2);
        ExecutorService hilos = Executors.newFixedThreadPool(2);
        try {
            Future<?> primera = hilos.submit(() -> inscribirCuandoArranquen(
                    taller.getId(), "Ana Pérez", "11111111", salida));
            Future<?> segunda = hilos.submit(() -> inscribirCuandoArranquen(
                    taller.getId(), "Beto Gómez", "22222222", salida));

            int confirmadas = 0;
            for (Future<?> future : List.of(primera, segunda)) {
                try {
                    future.get(30, TimeUnit.SECONDS);
                    confirmadas++;
                } catch (ExecutionException ex) {
                    fallos.add(ex.getCause());
                }
            }
            return confirmadas;
        } finally {
            hilos.shutdownNow();
        }
    }

    private void inscribirCuandoArranquen(Long tallerId, String nombre, String documento,
            CyclicBarrier salida) {
        try {
            salida.await(10, TimeUnit.SECONDS);
        } catch (Exception ex) {
            throw new IllegalStateException("No arrancaron juntas", ex);
        }
        servicio.inscribir(tallerId, nombre, documento);
    }
}
