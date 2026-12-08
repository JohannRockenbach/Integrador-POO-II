package edu.unam.talleres;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import java.time.LocalDate;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Verifica la estructura de paquetes por capa de ADR-005 y la independencia del
 * modelo de Spring MVC y JTE de ADR-002.
 *
 * El controlador sí puede usar el modelo: captura las excepciones del dominio
 * para mostrarlas como mensajes en la vista (ADR-002).
 */
class ArquitecturaTest {

    private static JavaClasses clases;

    @BeforeAll
    static void importarClases() {
        clases = new ClassFileImporter().importPackages("edu.unam.talleres");
    }

    @Test
    void noHayCiclosEntrePaquetes() {
        slices()
                .matching("edu.unam.talleres.(*)..")
                .should().beFreeOfCycles()
                .because("ADR-005: las capas se ordenan en un solo sentido y no forman ciclos")
                .check(clases);
    }

    @Test
    void elModeloNoDependeDeOtrasCapas() {
        noClasses().that().resideInAPackage("..modelo..")
                .should().dependOnClassesThat()
                .resideInAnyPackage("..controlador..", "..servicio..", "..repositorio..", "..dto..")
                .because("ADR-005: modelo es una hoja de la arquitectura")
                .check(clases);
    }

    @Test
    void elDtoNoDependeDeOtrasCapas() {
        noClasses().that().resideInAPackage("..dto..")
                .should().dependOnClassesThat()
                .resideInAnyPackage("..controlador..", "..servicio..", "..repositorio..", "..modelo..")
                .because("ADR-005: dto es una hoja de la arquitectura")
                .check(clases);
    }

    @Test
    void elRepositorioSoloUsaElModelo() {
        noClasses().that().resideInAPackage("..repositorio..")
                .should().dependOnClassesThat()
                .resideInAnyPackage("..controlador..", "..servicio..", "..dto..")
                .because("ADR-005: repositorio usa modelo y nada más")
                .check(clases);
    }

    @Test
    void elServicioNoUsaElControlador() {
        noClasses().that().resideInAPackage("..servicio..")
                .should().dependOnClassesThat()
                .resideInAPackage("..controlador..")
                .because("ADR-005: la dependencia va de controlador hacia servicio")
                .check(clases);
    }

    @Test
    void elControladorNoUsaElRepositorio() {
        noClasses().that().resideInAPackage("..controlador..")
                .should().dependOnClassesThat()
                .resideInAPackage("..repositorio..")
                .because("ADR-001 y ADR-005: el controlador habla con el servicio, nunca con el repositorio")
                .check(clases);
    }

    @Test
    void nadieUsaElControlador() {
        noClasses().that().resideOutsideOfPackage("..controlador..")
                .should().dependOnClassesThat()
                .resideInAPackage("..controlador..")
                .because("ADR-005: ningún paquete usa controlador")
                .check(clases);
    }

    @Test
    void elModeloNoDependeDeSpringNiDeJte() {
        noClasses().that().resideInAPackage("..modelo..")
                .should().dependOnClassesThat()
                .resideInAnyPackage("org.springframework..", "gg.jte..")
                .because("ADR-002: el dominio no depende de Spring ni de JTE")
                .check(clases);
    }

    @Test
    void elModeloNoLeeElReloj() {
        noClasses().that().resideInAPackage("..modelo..")
                .should().callMethod(LocalDate.class, "now")
                .because("ADR-010: la fecha actual llega por parámetro y las entidades no leen el reloj")
                .check(clases);
    }
}
