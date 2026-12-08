package edu.unam.talleres;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.AriaRole;
import edu.unam.talleres.modelo.EstadoInscripcion;
import edu.unam.talleres.modelo.Inscripcion;
import edu.unam.talleres.modelo.Taller;
import edu.unam.talleres.repositorio.InscripcionRepository;
import edu.unam.talleres.repositorio.TallerRepository;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.context.annotation.Import;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(RelojFijo.class)
class UC003CancelarUnaInscripcionIT {

    private static Playwright playwright;
    private static Browser browser;

    @LocalServerPort
    private int puerto;

    @Autowired
    private TallerRepository tallerRepository;

    @Autowired
    private InscripcionRepository inscripcionRepository;

    private BrowserContext contexto;
    private Page pagina;

    @BeforeAll
    static void abrirNavegador() {
        playwright = Playwright.create();
        browser = playwright.chromium().launch();
    }

    @AfterAll
    static void cerrarNavegador() {
        browser.close();
        playwright.close();
    }

    @BeforeEach
    void limpiar() {
        inscripcionRepository.deleteAll();
        tallerRepository.deleteAll();
        contexto = browser.newContext();
        pagina = contexto.newPage();
    }

    @AfterEach
    void cerrarContexto() {
        contexto.close();
    }

    private Taller taller(String nombre, int cupo) {
        return tallerRepository.save(new Taller(nombre, RelojFijo.HOY.plusDays(10), RelojFijo.HOY.plusDays(5), cupo, RelojFijo.HOY));
    }

    private Inscripcion inscripcion(Taller taller, String nombre, String documento) {
        return inscripcionRepository.save(new Inscripcion(taller, nombre, documento));
    }

    private void abrirFormulario(Page destino) {
        destino.navigate("http://localhost:" + puerto + "/inscripciones/cancelar");
    }

    private void cancelar(Page destino, String opcion) {
        destino.getByLabel("Inscripción").selectOption(opcion);
        destino.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Cancelar")).click();
    }

    @Test
    @UseCase(id = "UC-003", businessRules = { "BR-001", "BR-002" })
    void cancelaLaInscripcionYMuestraLaConfirmacion() {
        Taller taller = taller("Cerámica", 5);
        inscripcion(taller, "Ana Pérez", "30111222");
        inscripcion(taller, "Luis Gómez", "30333444");

        // Pasos 1 y 2: el bedel solicita cancelar y el sistema muestra las vigentes.
        abrirFormulario(pagina);
        assertThat(pagina.getByRole(AriaRole.HEADING)).containsText("Cancelar una inscripción");
        assertThat(pagina.getByLabel("Inscripción")).containsText("Cerámica - Ana Pérez - 30111222");
        assertThat(pagina.getByLabel("Inscripción")).containsText("Cerámica - Luis Gómez - 30333444");

        // Pasos 3 y 4: elige la inscripción y confirma.
        cancelar(pagina, "Cerámica - Ana Pérez - 30111222");

        assertThat(pagina.getByText("Inscripción cancelada.")).isVisible();
        assertThat(pagina.getByLabel("Inscripción")).not().containsText("Ana Pérez");
        assertThat(pagina.getByLabel("Inscripción")).containsText("Luis Gómez");

        // La cancelada se conserva como constancia; la otra sigue vigente.
        assertThat(inscripcionRepository.count()).isEqualTo(2);
        var vigentes = inscripcionRepository.findByEstadoOrderByIdAsc(EstadoInscripcion.VIGENTE);
        assertThat(vigentes).hasSize(1);
        assertThat(vigentes.get(0).getDocumento()).isEqualTo("30333444");
        var canceladas = inscripcionRepository.findByEstadoOrderByIdAsc(EstadoInscripcion.CANCELADA);
        assertThat(canceladas).hasSize(1);
        assertThat(canceladas.get(0).getDocumento()).isEqualTo("30111222");
    }

    @Test
    @UseCase(id = "UC-003", businessRules = { "BR-001" })
    void sinMasInscripcionesVigentesMuestraElAvisoVacio() {
        Taller taller = taller("Cerámica", 5);
        inscripcion(taller, "Ana Pérez", "30111222");

        abrirFormulario(pagina);
        cancelar(pagina, "Cerámica - Ana Pérez - 30111222");

        assertThat(pagina.getByText("Inscripción cancelada.")).isVisible();
        assertThat(pagina.getByText("No hay inscripciones vigentes.")).isVisible();
        assertThat(pagina.getByLabel("Inscripción")).hasCount(0);
    }

    @Test
    @UseCase(id = "UC-003", businessRules = { "BR-003" })
    void alCancelarElLugarVuelveAlCupoDelTaller() {
        Taller taller = taller("Cerámica", 1);
        inscripcion(taller, "Ana Pérez", "30111222");

        // Con el cupo cubierto, otra persona no puede inscribirse.
        pagina.navigate("http://localhost:" + puerto + "/inscripciones/nueva");
        pagina.getByLabel("Nombre").fill("Luis Gómez");
        pagina.getByLabel("Documento").fill("30333444");
        pagina.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Inscribir")).click();
        assertThat(pagina.getByText("El taller ya no tiene lugar.")).isVisible();

        // El bedel cancela la inscripción de Ana desde el menú.
        pagina.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Cancelar una inscripción")).click();
        cancelar(pagina, "Cerámica - Ana Pérez - 30111222");
        assertThat(pagina.getByText("Inscripción cancelada.")).isVisible();

        // El lugar liberado vuelve a estar disponible.
        pagina.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Inscribir un participante")).click();
        pagina.getByLabel("Nombre").fill("Luis Gómez");
        pagina.getByLabel("Documento").fill("30333444");
        pagina.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Inscribir")).click();
        assertThat(pagina.getByText("Participante inscripto.")).isVisible();

        var vigentes = inscripcionRepository.findByEstadoOrderByIdAsc(EstadoInscripcion.VIGENTE);
        assertThat(vigentes).hasSize(1);
        assertThat(vigentes.get(0).getDocumento()).isEqualTo("30333444");
    }

    @Test
    @UseCase(id = "UC-003", scenario = "A1: La inscripción ya no está vigente", businessRules = { "BR-001" })
    void conInscripcionQueYaNoEstaVigenteMuestraMensajeYNoCambiaNada() {
        Taller taller = taller("Cerámica", 5);
        inscripcion(taller, "Ana Pérez", "30111222");
        inscripcion(taller, "Luis Gómez", "30333444");

        // Dos pantallas abiertas sobre la misma inscripción.
        abrirFormulario(pagina);
        Page otraPantalla = contexto.newPage();
        abrirFormulario(otraPantalla);

        // La otra pantalla cancela primero la inscripción de Ana.
        cancelar(otraPantalla, "Cerámica - Ana Pérez - 30111222");
        assertThat(otraPantalla.getByText("Inscripción cancelada.")).isVisible();

        // Al confirmar (step 4) la primera pantalla ya no la encuentra vigente.
        cancelar(pagina, "Cerámica - Ana Pérez - 30111222");

        assertThat(pagina.getByText("La inscripción ya no está vigente.")).isVisible();
        assertThat(pagina.getByLabel("Inscripción")).not().containsText("Ana Pérez");
        assertThat(pagina.getByLabel("Inscripción")).containsText("Luis Gómez");
        assertThat(inscripcionRepository.findByEstadoOrderByIdAsc(EstadoInscripcion.CANCELADA)).hasSize(1);
        assertThat(inscripcionRepository.findByEstadoOrderByIdAsc(EstadoInscripcion.VIGENTE)).hasSize(1);
    }

    @Test
    @UseCase(id = "UC-003", scenario = "A2: El bedel abandona la cancelación")
    void abandonarNoCambiaNingunaInscripcion() {
        Taller taller = taller("Cerámica", 5);
        inscripcion(taller, "Ana Pérez", "30111222");

        // El bedel elige la inscripción pero no confirma y se va a otra opción del menú.
        abrirFormulario(pagina);
        pagina.getByLabel("Inscripción").selectOption("Cerámica - Ana Pérez - 30111222");
        pagina.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Inicio")).click();
        pagina.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Cancelar una inscripción")).click();

        // Al volver, la inscripción sigue vigente y no hay mensajes.
        assertThat(pagina.getByLabel("Inscripción")).containsText("Ana Pérez");
        assertThat(pagina.getByText("Inscripción cancelada.")).hasCount(0);
        assertThat(pagina.getByText("La inscripción ya no está vigente.")).hasCount(0);
        assertThat(inscripcionRepository.findByEstadoOrderByIdAsc(EstadoInscripcion.VIGENTE)).hasSize(1);
        assertThat(inscripcionRepository.findByEstadoOrderByIdAsc(EstadoInscripcion.CANCELADA)).isEmpty();
    }
}
