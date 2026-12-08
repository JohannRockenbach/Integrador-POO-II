package edu.unam.talleres;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;

import edu.unam.talleres.modelo.Inscripcion;
import edu.unam.talleres.modelo.InscripcionException;
import edu.unam.talleres.modelo.Taller;
import org.junit.jupiter.api.Test;

/**
 * Pruebas unitarias de la entidad Inscripcion: cada regla de UC-002 y UC-003 y
 * sus casos borde, sin base de datos ni contexto de Spring (ADR-002).
 */
class InscripcionTest {

    private static Taller unTaller() {
        return new Taller("Cerámica", RelojFijo.HOY.plusDays(10), RelojFijo.HOY.plusDays(5), 5, RelojFijo.HOY);
    }

    @UseCase(id = "UC-002", businessRules = { "BR-004" })
    @Test
    void naceVigente() {
        Inscripcion inscripcion = new Inscripcion(unTaller(), "Ana Pérez", "12345678");

        assertThat(inscripcion.getNombre()).isEqualTo("Ana Pérez");
        assertThat(inscripcion.getDocumento()).isEqualTo("12345678");
        assertThat(inscripcion.getTaller()).isNotNull();
        assertThatCode(inscripcion::cancelar).doesNotThrowAnyException();
    }

    @UseCase(id = "UC-002", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-001" })
    @Test
    void rechazaElTallerNulo() {
        assertThatThrownBy(() -> new Inscripcion(null, "Ana Pérez", "12345678"))
                .isInstanceOf(InscripcionException.class)
                .hasMessage("El taller es obligatorio.");
    }

    @UseCase(id = "UC-002", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-001" })
    @Test
    void rechazaElNombreNuloOEnBlanco() {
        assertThatThrownBy(() -> new Inscripcion(unTaller(), null, "12345678"))
                .isInstanceOf(InscripcionException.class)
                .hasMessage("El nombre es obligatorio.");

        assertThatThrownBy(() -> new Inscripcion(unTaller(), "   ", "12345678"))
                .isInstanceOf(InscripcionException.class)
                .hasMessage("El nombre es obligatorio.");
    }

    @UseCase(id = "UC-002", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-001" })
    @Test
    void rechazaElDocumentoNuloOEnBlanco() {
        assertThatThrownBy(() -> new Inscripcion(unTaller(), "Ana Pérez", null))
                .isInstanceOf(InscripcionException.class)
                .hasMessage("El documento es obligatorio.");

        assertThatThrownBy(() -> new Inscripcion(unTaller(), "Ana Pérez", "   "))
                .isInstanceOf(InscripcionException.class)
                .hasMessage("El documento es obligatorio.");
    }

    @UseCase(id = "UC-002", businessRules = { "BR-001" })
    @Test
    void recortaLosEspaciosDelNombreYDelDocumento() {
        Inscripcion inscripcion = new Inscripcion(unTaller(), "  Ana Pérez  ", "  12345678  ");

        assertThat(inscripcion.getNombre()).isEqualTo("Ana Pérez");
        assertThat(inscripcion.getDocumento()).isEqualTo("12345678");
    }

    @UseCase(id = "UC-002", businessRules = { "BR-006", "BR-007" })
    @Test
    void aceptaUnNombreDe100CaracteresYUnDocumentoDe9() {
        Inscripcion inscripcion = new Inscripcion(unTaller(), "a".repeat(100), "1".repeat(9));

        assertThat(inscripcion.getNombre()).isEqualTo("A" + "a".repeat(99));
        assertThat(inscripcion.getDocumento()).isEqualTo("1".repeat(9));
    }

    @UseCase(id = "UC-002", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-006" })
    @Test
    void rechazaElNombreDe101Caracteres() {
        assertThatThrownBy(() -> new Inscripcion(unTaller(), "a".repeat(101), "12345678"))
                .isInstanceOf(InscripcionException.class)
                .hasMessage("El nombre admite hasta 100 caracteres.");
    }

    @UseCase(id = "UC-002", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-006" })
    @Test
    void rechazaElDocumentoDe10Caracteres() {
        assertThatThrownBy(() -> new Inscripcion(unTaller(), "Ana Pérez", "1".repeat(10)))
                .isInstanceOf(InscripcionException.class)
                .hasMessage("El documento admite hasta 9 caracteres.");
    }

    @UseCase(id = "UC-002", businessRules = { "BR-006" })
    @Test
    void losEspaciosDeLosExtremosNoCuentanParaElLargo() {
        Inscripcion inscripcion = new Inscripcion(unTaller(),
                "  " + "a".repeat(100) + "  ", "  " + "1".repeat(9) + "  ");

        assertThat(inscripcion.getNombre()).isEqualTo("A" + "a".repeat(99));
        assertThat(inscripcion.getDocumento()).isEqualTo("1".repeat(9));
    }

    @UseCase(id = "UC-002", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-007" })
    @Test
    void rechazaElDocumentoDe6Digitos() {
        assertThatThrownBy(() -> new Inscripcion(unTaller(), "Ana Pérez", "123456"))
                .isInstanceOf(InscripcionException.class)
                .hasMessage("El documento admite solo números, entre 7 y 9 dígitos.");
    }

    @UseCase(id = "UC-002", businessRules = { "BR-007" })
    @Test
    void aceptaUnDocumentoDe7Digitos() {
        Inscripcion inscripcion = new Inscripcion(unTaller(), "Ana Pérez", "1234567");

        assertThat(inscripcion.getDocumento()).isEqualTo("1234567");
    }

    @UseCase(id = "UC-002", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-007" })
    @Test
    void rechazaElDocumentoConLetras() {
        assertThatThrownBy(() -> new Inscripcion(unTaller(), "Ana Pérez", "1234567A"))
                .isInstanceOf(InscripcionException.class)
                .hasMessage("El documento admite solo números, entre 7 y 9 dígitos.");
    }

    @UseCase(id = "UC-002", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-008" })
    @Test
    void rechazaElNombreConNumeros() {
        assertThatThrownBy(() -> new Inscripcion(unTaller(), "Ana Pérez 2", "12345678"))
                .isInstanceOf(InscripcionException.class)
                .hasMessage("El nombre admite solo letras, espacios, apóstrofos y guiones.");
    }

    @UseCase(id = "UC-002", businessRules = { "BR-008" })
    @Test
    void normalizaLasMayusculasYLosEspaciosDelNombre() {
        Inscripcion inscripcion = new Inscripcion(unTaller(), "  mARÍA    jOSÉ   ÑANDÚ  ", "12345678");

        assertThat(inscripcion.getNombre()).isEqualTo("María José Ñandú");
    }

    @UseCase(id = "UC-002", businessRules = { "BR-008" })
    @Test
    void poneMayusculaDespuesDeCadaGuionYApostrofo() {
        Inscripcion inscripcion = new Inscripcion(unTaller(), "ANA-maría o'connor d’ELÍA", "12345678");

        assertThat(inscripcion.getNombre()).isEqualTo("Ana-María O'Connor D’Elía");
    }

    @UseCase(id = "UC-003", businessRules = { "BR-001" })
    @Test
    void noSeCancelaDosVeces() {
        Inscripcion inscripcion = new Inscripcion(unTaller(), "Ana Pérez", "12345678");
        inscripcion.cancelar();

        assertThatThrownBy(inscripcion::cancelar)
                .isInstanceOf(InscripcionException.class)
                .hasMessage("La inscripción ya no está vigente.");
    }

    @UseCase(id = "UC-003", businessRules = { "BR-002" })
    @Test
    void laCancelacionConservaLaConstancia() {
        Taller taller = unTaller();
        Inscripcion inscripcion = new Inscripcion(taller, "Ana Pérez", "12345678");
        inscripcion.cancelar();

        assertThat(inscripcion.getTaller()).isSameAs(taller);
        assertThat(inscripcion.getNombre()).isEqualTo("Ana Pérez");
        assertThat(inscripcion.getDocumento()).isEqualTo("12345678");
    }
}
