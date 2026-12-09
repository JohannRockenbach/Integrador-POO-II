package edu.unam.talleres;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;

import edu.unam.talleres.modelo.InscripcionException;
import edu.unam.talleres.modelo.SituacionTaller;
import edu.unam.talleres.modelo.Taller;
import edu.unam.talleres.modelo.TallerException;
import org.junit.jupiter.api.Test;

/**
 * Pruebas unitarias de la entidad Taller: cada regla de UC-001, UC-002, UC-005, UC-007
 * y sus casos borde, sin base de datos ni contexto de Spring (ADR-002).
 *
 * La fecha de alta se pasa como parámetro (ADR-010), así que las pruebas no
 * dependen del día en que se ejecutan.
 */
class TallerTest {

    private static final LocalDate HOY = RelojFijo.HOY;

    private static LocalDate inicio() {
        return HOY.plusDays(10);
    }

    private static LocalDate limite() {
        return HOY.plusDays(5);
    }

    private static Taller unTaller(int cupo) {
        return new Taller("Cerámica", inicio(), limite(), cupo, HOY);
    }

    @UseCase(id = "UC-001", businessRules = { "BR-001" })
    @Test
    void rechazaElNombreNuloOEnBlanco() {
        assertThatThrownBy(() -> new Taller(null, inicio(), limite(), 5, HOY))
                .isInstanceOf(TallerException.class)
                .hasMessage("El nombre es obligatorio.");

        assertThatThrownBy(() -> new Taller("   ", inicio(), limite(), 5, HOY))
                .isInstanceOf(TallerException.class)
                .hasMessage("El nombre es obligatorio.");
    }

    @UseCase(id = "UC-001", businessRules = { "BR-001" })
    @Test
    void rechazaLaFechaDeInicioNula() {
        assertThatThrownBy(() -> new Taller("Cerámica", null, limite(), 5, HOY))
                .isInstanceOf(TallerException.class)
                .hasMessage("La fecha de inicio es obligatoria.");
    }

    @UseCase(id = "UC-001", businessRules = { "BR-001" })
    @Test
    void rechazaLaFechaLimiteNula() {
        assertThatThrownBy(() -> new Taller("Cerámica", inicio(), null, 5, HOY))
                .isInstanceOf(TallerException.class)
                .hasMessage("La fecha límite de inscripción es obligatoria.");
    }

    @UseCase(id = "UC-001", scenario = "A1: Fechas inválidas", businessRules = { "BR-001" })
    @Test
    void rechazaLaFechaDeInicioQueNoEsPosteriorALaFechaDeAlta() {
        assertThatThrownBy(() -> new Taller("Cerámica", HOY, limite(), 5, HOY))
                .isInstanceOf(TallerException.class)
                .hasMessage("La fecha de inicio debe ser posterior a la fecha de alta.");

        assertThatThrownBy(() -> new Taller("Cerámica", HOY.minusDays(1), limite(), 5, HOY))
                .isInstanceOf(TallerException.class)
                .hasMessage("La fecha de inicio debe ser posterior a la fecha de alta.");
    }

    @UseCase(id = "UC-001", scenario = "A1: Fechas inválidas", businessRules = { "BR-001" })
    @Test
    void rechazaLaFechaLimiteQueNoEsPosteriorALaFechaDeAlta() {
        assertThatThrownBy(() -> new Taller("Cerámica", inicio(), HOY, 5, HOY))
                .isInstanceOf(TallerException.class)
                .hasMessage("La fecha límite de inscripción debe ser posterior a la fecha de alta.");
    }

    @UseCase(id = "UC-001", scenario = "A1: Fechas inválidas", businessRules = { "BR-001" })
    @Test
    void rechazaLaFechaLimitePosteriorALaFechaDeInicio() {
        assertThatThrownBy(() -> new Taller("Cerámica", inicio(), inicio().plusDays(1), 5, HOY))
                .isInstanceOf(TallerException.class)
                .hasMessage("La fecha límite de inscripción no puede ser posterior a la fecha de inicio.");
    }

    @UseCase(id = "UC-001", businessRules = { "BR-001" })
    @Test
    void aceptaLaFechaLimiteIgualALaFechaDeInicio() {
        assertThatCode(() -> new Taller("Cerámica", inicio(), inicio(), 5, HOY))
                .doesNotThrowAnyException();
    }

    @UseCase(id = "UC-001", businessRules = { "BR-002" })
    @Test
    void rechazaElCupoFueraDeRango() {
        for (int cupo : new int[] { 0, -1, 101 }) {
            assertThatThrownBy(() -> new Taller("Cerámica", inicio(), limite(), cupo, HOY))
                    .isInstanceOf(TallerException.class)
                    .hasMessage("El cupo debe ser un número entero mayor que cero y menor o igual a cien.");
        }
    }

    @UseCase(id = "UC-001", businessRules = { "BR-002" })
    @Test
    void aceptaLosCuposDeLosExtremos() {
        assertThatCode(() -> unTaller(1)).doesNotThrowAnyException();
        assertThatCode(() -> unTaller(100)).doesNotThrowAnyException();
    }

    @UseCase(id = "UC-001", businessRules = { "BR-003" })
    @Test
    void naceAbiertoYPuedeRecibirInscripciones() {
        assertThat(unTaller(5).inscribir("Ana Pérez", "30111222", 0, false)).isNotNull();
    }

    @UseCase(id = "UC-001", businessRules = { "BR-001" })
    @Test
    void guardaElNombreSinEspaciosAlRededor() {
        Taller taller = new Taller("  Cerámica  ", inicio(), limite(), 5, HOY);

        assertThat(taller.getNombre()).isEqualTo("Cerámica");
    }

    @UseCase(id = "UC-001", businessRules = { "BR-004" })
    @Test
    void aceptaUnNombreDeCienCaracteres() {
        String nombre = "a".repeat(100);

        Taller taller = new Taller(nombre, inicio(), limite(), 5, HOY);

        assertThat(taller.getNombre()).isEqualTo(nombre);
    }

    @UseCase(id = "UC-001", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-004" })
    @Test
    void rechazaUnNombreDeCientoUnCaracteres() {
        assertThatThrownBy(() -> new Taller("a".repeat(101), inicio(), limite(), 5, HOY))
                .isInstanceOf(TallerException.class)
                .hasMessage("El nombre admite hasta 100 caracteres.");
    }

    @UseCase(id = "UC-001", businessRules = { "BR-004" })
    @Test
    void noCuentaLosEspaciosDeLosExtremosParaElLargoDelNombre() {
        String nombre = "a".repeat(100);

        Taller taller = new Taller("   " + nombre + "   ", inicio(), limite(), 5, HOY);

        assertThat(taller.getNombre()).isEqualTo(nombre);
    }

    @UseCase(id = "UC-001", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-004" })
    @Test
    void rechazaUnNombreDeCientoUnCaracteresAunConEspaciosEnLosExtremos() {
        assertThatThrownBy(() -> new Taller("  " + "a".repeat(101) + "  ", inicio(), limite(), 5, HOY))
                .isInstanceOf(TallerException.class)
                .hasMessage("El nombre admite hasta 100 caracteres.");
    }

    @UseCase(id = "UC-002", businessRules = { "BR-005" })
    @Test
    void laInscripcionEstaAbiertaHastaLaFechaLimiteInclusive() {
        Taller taller = unTaller(5);

        assertThat(taller.inscripcionAbierta(limite().minusDays(1))).isTrue();
        assertThat(taller.inscripcionAbierta(limite())).isTrue();
        assertThat(taller.inscripcionAbierta(limite().plusDays(1))).isFalse();
    }

    @UseCase(id = "UC-002", scenario = "A6: La inscripción ya cerró", businessRules = { "BR-005" })
    @Test
    void rechazaLaInscripcionCuandoYaCerro() {
        assertThatThrownBy(() -> unTaller(5).controlarInscripcionAbierta(limite().plusDays(1)))
                .isInstanceOf(InscripcionException.class)
                .hasMessage("La inscripción al taller ya cerró.");
    }

    @UseCase(id = "UC-002", businessRules = { "BR-002" })
    @Test
    void inscribeMientrasLasVigentesNoCubranElCupo() {
        Taller taller = unTaller(5);

        assertThat(taller.inscribir("Ana Pérez", "30111222", 0, false)).isNotNull();
        assertThat(taller.inscribir("Ana Pérez", "30111222", 4, false)).isNotNull();
    }

    @UseCase(id = "UC-002", scenario = "A2: Cupo completo", businessRules = { "BR-002" })
    @Test
    void rechazaLaInscripcionCuandoElCupoEstaLleno() {
        assertThatThrownBy(() -> unTaller(5).inscribir("Ana Pérez", "30111222", 5, false))
                .isInstanceOf(InscripcionException.class)
                .hasMessage("El taller ya no tiene lugar.");
    }

    @UseCase(id = "UC-002", businessRules = { "BR-002" })
    @Test
    void conCupoUnoAceptaUnaInscripcionYRechazaLaSiguiente() {
        Taller taller = unTaller(1);

        assertThat(taller.inscribir("Ana Pérez", "30111222", 0, false)).isNotNull();
        assertThatThrownBy(() -> taller.inscribir("Luis Gómez", "30999888", 1, false))
                .isInstanceOf(InscripcionException.class)
                .hasMessage("El taller ya no tiene lugar.");
    }

    @UseCase(id = "UC-002", businessRules = { "BR-002" })
    @Test
    void conCupoCienAceptaLaInscripcionNumeroCienYRechazaLaCientoUno() {
        Taller taller = unTaller(100);

        assertThat(taller.inscribir("Ana Pérez", "30111222", 99, false)).isNotNull();
        assertThatThrownBy(() -> taller.inscribir("Luis Gómez", "30999888", 100, false))
                .isInstanceOf(InscripcionException.class)
                .hasMessage("El taller ya no tiene lugar.");
    }

    @UseCase(id = "UC-002", scenario = "A3: Documento ya inscripto", businessRules = { "BR-003" })
    @Test
    void rechazaLaInscripcionDuplicada() {
        assertThatThrownBy(() -> unTaller(5).inscribir("Ana Pérez", "30111222", 1, true))
                .isInstanceOf(InscripcionException.class)
                .hasMessage("La persona ya está inscripta en el taller.");
    }

    @UseCase(id = "UC-002", businessRules = { "BR-002", "BR-003" })
    @Test
    void conElCupoLlenoYDuplicadoPrevaleceElCupo() {
        assertThatThrownBy(() -> unTaller(1).inscribir("Ana Pérez", "30111222", 1, true))
                .isInstanceOf(InscripcionException.class)
                .hasMessage("El taller ya no tiene lugar.");
    }

    @UseCase(id = "UC-005", businessRules = { "BR-002" })
    @Test
    void cerrarDejaLaInscripcionCerradaAntesDeLaFechaLimite() {
        Taller taller = unTaller(5);

        taller.cerrar(HOY);

        assertThat(taller.inscripcionAbierta(HOY)).isFalse();
    }

    @UseCase(id = "UC-005", businessRules = { "BR-002" })
    @Test
    void cerrarSeAceptaElMismoDiaDeLaFechaLimite() {
        Taller taller = unTaller(5);

        taller.cerrar(limite());

        assertThat(taller.inscripcionAbierta(limite())).isFalse();
    }

    @UseCase(id = "UC-005", scenario = "A2: El taller ya no tiene la inscripción abierta",
            businessRules = { "BR-002" })
    @Test
    void cerrarSeRechazaSiVencioLaFechaLimiteYNoCambiaElEstado() {
        Taller taller = unTaller(5);

        assertThatThrownBy(() -> taller.cerrar(limite().plusDays(1)))
                .isInstanceOf(TallerException.class)
                .hasMessage("El taller ya no tiene la inscripción abierta.");
        // Con una fecha dentro del plazo sigue abierta: el rechazo no lo cerró.
        assertThat(taller.inscripcionAbierta(limite())).isTrue();
    }

    @UseCase(id = "UC-005", scenario = "A2: El taller ya no tiene la inscripción abierta",
            businessRules = { "BR-002", "BR-004" })
    @Test
    void cerrarSeRechazaSiElTallerYaEstabaCerrado() {
        Taller taller = unTaller(5);
        taller.cerrar(HOY);

        assertThatThrownBy(() -> taller.cerrar(HOY))
                .isInstanceOf(TallerException.class)
                .hasMessage("El taller ya no tiene la inscripción abierta.");
        assertThat(taller.inscripcionAbierta(HOY)).isFalse();
    }

    @UseCase(id = "UC-005", businessRules = { "BR-004" })
    @Test
    void elTallerCerradoRechazaLaInscripcion() {
        Taller taller = unTaller(5);
        taller.cerrar(HOY);

        assertThatThrownBy(() -> taller.controlarInscripcionAbierta(HOY))
                .isInstanceOf(InscripcionException.class)
                .hasMessage("La inscripción al taller ya cerró.");
    }

    @UseCase(id = "UC-006", scenario = "A2: El cupo queda por debajo de las inscripciones vigentes",
            businessRules = { "BR-003" })
    @Test
    void editarRechazaElCupoMenorQueLasVigentesYAceptaElIgual() {
        Taller taller = unTaller(5);

        assertThatThrownBy(() -> taller.editar("Cerámica", inicio(), limite(), 2, 3))
                .isInstanceOf(TallerException.class)
                .hasMessage("El cupo no puede ser menor que la cantidad de inscripciones vigentes.");
        assertThat(taller.getCupo()).isEqualTo(5);

        taller.editar("Cerámica", inicio(), limite(), 3, 3);

        assertThat(taller.getCupo()).isEqualTo(3);
    }

    // Dado de alta diez días antes para que la fecha límite pueda ser hoy o estar vencida.
    private static Taller tallerConFechaLimiteEn(int dias) {
        return new Taller("Cerámica", inicio(), HOY.plusDays(dias), 5, HOY.minusDays(10));
    }

    @UseCase(id = "UC-007", businessRules = { "BR-002", "BR-003" })
    @Test
    void conSeisDiasHastaLaFechaLimiteNoCierraPronto() {
        Taller taller = tallerConFechaLimiteEn(6);

        assertThat(taller.cierraPronto(HOY)).isFalse();
        assertThat(taller.situacion(HOY)).isEqualTo(SituacionTaller.ABIERTO);
    }

    @UseCase(id = "UC-007", businessRules = { "BR-002", "BR-003" })
    @Test
    void conCincoDiasHastaLaFechaLimiteCierraPronto() {
        Taller taller = tallerConFechaLimiteEn(5);

        assertThat(taller.cierraPronto(HOY)).isTrue();
        assertThat(taller.situacion(HOY)).isEqualTo(SituacionTaller.CIERRA_PRONTO);
    }

    @UseCase(id = "UC-007", businessRules = { "BR-002", "BR-003" })
    @Test
    void elDiaDeLaFechaLimiteCierraPronto() {
        Taller taller = tallerConFechaLimiteEn(0);

        assertThat(taller.cierraPronto(HOY)).isTrue();
        assertThat(taller.situacion(HOY)).isEqualTo(SituacionTaller.CIERRA_PRONTO);
    }

    @UseCase(id = "UC-007", businessRules = { "BR-001", "BR-002", "BR-003" })
    @Test
    void conLaFechaLimiteVencidaNoCierraProntoYEstaCerrado() {
        Taller taller = tallerConFechaLimiteEn(-1);

        assertThat(taller.cierraPronto(HOY)).isFalse();
        assertThat(taller.situacion(HOY)).isEqualTo(SituacionTaller.CERRADO);
    }

    @UseCase(id = "UC-007", businessRules = { "BR-001", "BR-002", "BR-003" })
    @Test
    void elTallerCerradoPorElBedelNoCierraProntoAunqueEsteEnPlazo() {
        Taller taller = tallerConFechaLimiteEn(3);
        taller.cerrar(HOY);

        assertThat(taller.cierraPronto(HOY)).isFalse();
        assertThat(taller.situacion(HOY)).isEqualTo(SituacionTaller.CERRADO);
    }
}
