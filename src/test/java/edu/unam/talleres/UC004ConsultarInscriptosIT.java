package edu.unam.talleres;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.SelectOption;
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
class UC004ConsultarInscriptosIT {

    private static final String SIN_INSCRIPTOS = "El taller no tiene inscriptos vigentes.";
    private static final String TALLER_NO_ENCONTRADO = "No se encontró el taller.";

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

    private Inscripcion cancelada(Taller taller, String nombre, String documento) {
        Inscripcion inscripcion = new Inscripcion(taller, nombre, documento);
        inscripcion.cancelar();
        return inscripcionRepository.save(inscripcion);
    }

    private void abrirConsulta(Page destino) {
        destino.navigate("http://localhost:" + puerto + "/talleres");
    }

    private void consultar(Page destino, String taller) {
        destino.getByLabel("Taller").selectOption(new SelectOption().setLabel(taller));
        destino.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Consultar")).click();
    }

    @Test
    @UseCase(id = "UC-004", businessRules = { "BR-001", "BR-002" })
    void alElegirUnTallerMuestraLosInscriptosVigentesConNombreYDocumento() {
        Taller ceramica = taller("Cerámica", 5);
        Taller pintura = taller("Pintura", 5);
        inscripcion(ceramica, "Ana Pérez", "30111222");
        inscripcion(ceramica, "Luis Gómez", "30333444");
        inscripcion(pintura, "Marta Díaz", "30555666");

        // Pasos 1 y 2: el bedel solicita la consulta y el sistema muestra los talleres.
        abrirConsulta(pagina);
        assertThat(pagina.getByRole(AriaRole.HEADING)).containsText("Consultar inscriptos");
        assertThat(pagina.getByLabel("Taller")).containsText("Cerámica");
        assertThat(pagina.getByLabel("Taller")).containsText("Pintura");
        assertThat(pagina.getByText("Ana Pérez")).hasCount(0);

        // Pasos 3 y 4: elige el taller y ve sus inscriptos vigentes con nombre y documento.
        consultar(pagina, "Cerámica");

        assertThat(pagina.getByText("Inscriptos de Cerámica")).isVisible();
        assertThat(pagina.getByRole(AriaRole.CELL, new Page.GetByRoleOptions().setName("Ana Pérez"))).isVisible();
        assertThat(pagina.getByRole(AriaRole.CELL, new Page.GetByRoleOptions().setName("30111222"))).isVisible();
        assertThat(pagina.getByRole(AriaRole.CELL, new Page.GetByRoleOptions().setName("Luis Gómez"))).isVisible();
        assertThat(pagina.getByRole(AriaRole.CELL, new Page.GetByRoleOptions().setName("30333444"))).isVisible();
        assertThat(pagina.getByText("Marta Díaz")).hasCount(0);
        assertThat(pagina.getByText(SIN_INSCRIPTOS)).hasCount(0);

        // La consulta no modifica datos.
        assertThat(inscripcionRepository.count()).isEqualTo(3);
    }

    @Test
    @UseCase(id = "UC-004", businessRules = { "BR-001" })
    void noMuestraLasInscripcionesCanceladas() {
        Taller taller = taller("Cerámica", 5);
        inscripcion(taller, "Ana Pérez", "30111222");
        cancelada(taller, "Luis Gómez", "30333444");

        abrirConsulta(pagina);
        consultar(pagina, "Cerámica");

        assertThat(pagina.getByRole(AriaRole.CELL, new Page.GetByRoleOptions().setName("Ana Pérez"))).isVisible();
        assertThat(pagina.getByText("Luis Gómez")).hasCount(0);
        assertThat(pagina.getByText("30333444")).hasCount(0);
    }

    @Test
    @UseCase(id = "UC-004", scenario = "A1: Taller sin inscriptos vigentes", businessRules = { "BR-001" })
    void tallerSinInscriptosVigentesMuestraElMensaje() {
        Taller conCanceladas = taller("Cerámica", 5);
        cancelada(conCanceladas, "Luis Gómez", "30333444");
        taller("Pintura", 5);

        // Un taller sin inscripciones.
        abrirConsulta(pagina);
        consultar(pagina, "Pintura");
        assertThat(pagina.getByText("Inscriptos de Pintura")).isVisible();
        assertThat(pagina.getByText(SIN_INSCRIPTOS)).isVisible();
        assertThat(pagina.getByRole(AriaRole.TABLE)).hasCount(0);

        // Un taller con solo inscripciones canceladas.
        consultar(pagina, "Cerámica");
        assertThat(pagina.getByText("Inscriptos de Cerámica")).isVisible();
        assertThat(pagina.getByText(SIN_INSCRIPTOS)).isVisible();
        assertThat(pagina.getByText("Luis Gómez")).hasCount(0);
        assertThat(pagina.getByRole(AriaRole.TABLE)).hasCount(0);
    }

    @Test
    @UseCase(id = "UC-004", scenario = "A2: El bedel abandona la consulta")
    void abandonarNoMuestraResultadosNiCambiaNingunDato() {
        Taller taller = taller("Cerámica", 5);
        inscripcion(taller, "Ana Pérez", "30111222");
        cancelada(taller, "Luis Gómez", "30333444");

        // El bedel abre la consulta, no elige ningún taller, se va al inicio y vuelve por el menú.
        abrirConsulta(pagina);
        pagina.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Inicio")).click();
        pagina.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Consultar inscriptos")).click();

        assertThat(pagina.getByRole(AriaRole.HEADING)).containsText("Consultar inscriptos");
        assertThat(pagina.getByText("Inscriptos de")).hasCount(0);
        assertThat(pagina.getByText("Ana Pérez")).hasCount(0);
        assertThat(pagina.getByText(SIN_INSCRIPTOS)).hasCount(0);
        assertThat(tallerRepository.count()).isEqualTo(1);
        assertThat(inscripcionRepository.findByEstadoOrderByIdAsc(EstadoInscripcion.VIGENTE)).hasSize(1);
        assertThat(inscripcionRepository.findByEstadoOrderByIdAsc(EstadoInscripcion.CANCELADA)).hasSize(1);
    }

    @Test
    @UseCase(id = "UC-004", scenario = "A3: El taller no existe")
    void unTallerInexistenteMuestraElMensajeDeTallerNoEncontrado() {
        Taller taller = taller("Cerámica", 5);
        inscripcion(taller, "Ana Pérez", "30111222");

        // ADR-006: no hay redirección; la consulta vuelve a mostrarse con el mensaje.
        pagina.navigate("http://localhost:" + puerto + "/talleres?tallerId=999999");

        assertThat(pagina.getByText(TALLER_NO_ENCONTRADO)).isVisible();
        assertThat(pagina.getByRole(AriaRole.HEADING)).containsText("Consultar inscriptos");
        assertThat(pagina.getByLabel("Taller")).containsText("Cerámica");
        assertThat(pagina.getByText("Inscriptos de")).hasCount(0);
        assertThat(pagina.getByText("Ana Pérez")).hasCount(0);
        assertThat(inscripcionRepository.count()).isEqualTo(1);
    }
}
