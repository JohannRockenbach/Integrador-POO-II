package edu.unam.talleres;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;

import edu.unam.talleres.modelo.InscripcionException;
import edu.unam.talleres.modelo.Taller;
import edu.unam.talleres.modelo.TallerException;
import org.junit.jupiter.api.Test;

/**
 * Pruebas unitarias de la entidad Taller: cada regla de UC-001 y sus casos
 * borde, sin base de datos ni contexto de Spring (ADR-002).
 */
class TallerTest {

    private static LocalDate enDiezDias() {
        return LocalDate.now().plusDays(10);
    }

    @UseCase(id = "UC-001", businessRules = { "BR-001" })
    @Test
    void rechazaElNombreNuloOEnBlanco() {
        assertThatThrownBy(() -> new Taller(null, enDiezDias(), 5))
                .isInstanceOf(TallerException.class)
                .hasMessage("El nombre es obligatorio.");

        assertThatThrownBy(() -> new Taller("   ", enDiezDias(), 5))
                .isInstanceOf(TallerException.class)
                .hasMessage("El nombre es obligatorio.");
    }

    @UseCase(id = "UC-001", businessRules = { "BR-001" })
    @Test
    void rechazaLaFechaNula() {
        assertThatThrownBy(() -> new Taller("Cerámica", null, 5))
                .isInstanceOf(TallerException.class)
                .hasMessage("La fecha es obligatoria.");
    }

    @UseCase(id = "UC-001", businessRules = { "BR-001" })
    @Test
    void rechazaLaFechaQueNoEsPosteriorAHoy() {
        assertThatThrownBy(() -> new Taller("Cerámica", LocalDate.now(), 5))
                .isInstanceOf(TallerException.class)
                .hasMessage("La fecha debe ser posterior a la fecha actual.");

        assertThatThrownBy(() -> new Taller("Cerámica", LocalDate.now().minusDays(1), 5))
                .isInstanceOf(TallerException.class)
                .hasMessage("La fecha debe ser posterior a la fecha actual.");
    }

    @UseCase(id = "UC-001", businessRules = { "BR-002" })
    @Test
    void rechazaElCupoFueraDeRango() {
        for (int cupo : new int[] { 0, -1, 101 }) {
            assertThatThrownBy(() -> new Taller("Cerámica", enDiezDias(), cupo))
                    .isInstanceOf(TallerException.class)
                    .hasMessage("El cupo debe ser un número entero mayor que cero y menor o igual a cien.");
        }
    }

    @UseCase(id = "UC-001", businessRules = { "BR-002" })
    @Test
    void aceptaLosCuposDeLosExtremos() {
        assertThatCode(() -> new Taller("Cerámica", enDiezDias(), 1)).doesNotThrowAnyException();
        assertThatCode(() -> new Taller("Cerámica", enDiezDias(), 100)).doesNotThrowAnyException();
    }

    @UseCase(id = "UC-001", businessRules = { "BR-003" })
    @Test
    void naceAbiertoYPuedeRecibirInscripciones() {
        Taller taller = new Taller("Cerámica", enDiezDias(), 5);

        assertThat(taller.inscribir("Ana Pérez", "30111222", 0, false)).isNotNull();
    }

    @UseCase(id = "UC-001", businessRules = { "BR-001" })
    @Test
    void guardaElNombreSinEspaciosAlRededor() {
        Taller taller = new Taller("  Cerámica  ", enDiezDias(), 5);

        assertThat(taller.getNombre()).isEqualTo("Cerámica");
    }

    @UseCase(id = "UC-001", businessRules = { "BR-001" })
    @Test
    void aceptaLaFechaDeManiana() {
        assertThatCode(() -> new Taller("Cerámica", LocalDate.now().plusDays(1), 5)).doesNotThrowAnyException();
    }

    @UseCase(id = "UC-002", businessRules = { "BR-002" })
    @Test
    void inscribeMientrasLasVigentesNoCubranElCupo() {
        Taller taller = new Taller("Cerámica", enDiezDias(), 5);

        assertThat(taller.inscribir("Ana Pérez", "30111222", 0, false)).isNotNull();
        assertThat(taller.inscribir("Ana Pérez", "30111222", 4, false)).isNotNull();
    }

    @UseCase(id = "UC-002", scenario = "A2: Cupo completo", businessRules = { "BR-002" })
    @Test
    void rechazaLaInscripcionCuandoElCupoEstaLleno() {
        Taller taller = new Taller("Cerámica", enDiezDias(), 5);

        assertThatThrownBy(() -> taller.inscribir("Ana Pérez", "30111222", 5, false))
                .isInstanceOf(InscripcionException.class)
                .hasMessage("El taller ya no tiene lugar.");
    }

    @UseCase(id = "UC-002", scenario = "A2: Cupo completo", businessRules = { "BR-002" })
    @Test
    void rechazaLaInscripcionSiLasVigentesSuperanElCupo() {
        Taller taller = new Taller("Cerámica", enDiezDias(), 5);

        assertThatThrownBy(() -> taller.inscribir("Ana Pérez", "30111222", 6, false))
                .isInstanceOf(InscripcionException.class)
                .hasMessage("El taller ya no tiene lugar.");
    }

    @UseCase(id = "UC-002", businessRules = { "BR-002" })
    @Test
    void conCupoUnoAceptaUnaInscripcionYRechazaLaSiguiente() {
        Taller taller = new Taller("Cerámica", enDiezDias(), 1);

        assertThat(taller.inscribir("Ana Pérez", "30111222", 0, false)).isNotNull();
        assertThatThrownBy(() -> taller.inscribir("Luis Gómez", "30999888", 1, false))
                .isInstanceOf(InscripcionException.class)
                .hasMessage("El taller ya no tiene lugar.");
    }

    @UseCase(id = "UC-002", businessRules = { "BR-002" })
    @Test
    void conCupoCienAceptaLaInscripcionNumeroCienYRechazaLaCientoUno() {
        Taller taller = new Taller("Cerámica", enDiezDias(), 100);

        assertThat(taller.inscribir("Ana Pérez", "30111222", 99, false)).isNotNull();
        assertThatThrownBy(() -> taller.inscribir("Luis Gómez", "30999888", 100, false))
                .isInstanceOf(InscripcionException.class)
                .hasMessage("El taller ya no tiene lugar.");
    }

    @UseCase(id = "UC-002", scenario = "A3: Documento ya inscripto", businessRules = { "BR-003" })
    @Test
    void rechazaLaInscripcionDuplicada() {
        Taller taller = new Taller("Cerámica", enDiezDias(), 5);

        assertThatThrownBy(() -> taller.inscribir("Ana Pérez", "30111222", 1, true))
                .isInstanceOf(InscripcionException.class)
                .hasMessage("La persona ya está inscripta en el taller.");
    }

    @UseCase(id = "UC-002", businessRules = { "BR-002", "BR-003" })
    @Test
    void conElCupoLlenoYDuplicadoPrevaleceElCupo() {
        Taller taller = new Taller("Cerámica", enDiezDias(), 1);

        assertThatThrownBy(() -> taller.inscribir("Ana Pérez", "30111222", 1, true))
                .isInstanceOf(InscripcionException.class)
                .hasMessage("El taller ya no tiene lugar.");
    }
}
