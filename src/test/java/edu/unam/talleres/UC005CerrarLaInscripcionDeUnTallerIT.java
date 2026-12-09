package edu.unam.talleres;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.AriaRole;
import edu.unam.talleres.modelo.Taller;
import edu.unam.talleres.repositorio.InscripcionRepository;
import edu.unam.talleres.repositorio.TallerRepository;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * UC-005 en el navegador, con el reloj fijo (ADR-010). Los talleres se dan de alta
 * diez días antes de {@link RelojFijo#HOY} para que la fecha límite pueda quedar
 * hoy o ya vencida. A3 se prueba en el servidor.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(RelojFijo.class)
class UC005CerrarLaInscripcionDeUnTallerIT {

    private static final String CERRADO_OK = "La inscripción del taller quedó cerrada.";
    private static final String YA_NO_ABIERTA = "El taller ya no tiene la inscripción abierta.";

    private static Playwright playwright;
    private static Browser browser;

    @LocalServerPort
    private int puerto;

    @Autowired
    private TallerRepository tallerRepository;

    @Autowired
    private InscripcionRepository inscripcionRepository;

    @Autowired
    private JdbcTemplate jdbc;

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

    private Taller tallerConFechaLimite(String nombre, LocalDate fechaLimite) {
        LocalDate alta = RelojFijo.HOY.minusDays(10);
        return tallerRepository.save(new Taller(nombre, RelojFijo.HOY.plusDays(5), fechaLimite, 5, alta));
    }

    private Taller tallerAbierto(String nombre) {
        return tallerConFechaLimite(nombre, RelojFijo.HOY.plusDays(3));
    }

    private String estado(Taller taller) {
        return jdbc.queryForObject("select estado from taller where id = ?", String.class, taller.getId());
    }

    private String url(String ruta) {
        return "http://localhost:" + puerto + ruta;
    }

    private static Locator enlaceDelMenu(Page page, String nombre) {
        return page.getByRole(AriaRole.NAVIGATION, new Page.GetByRoleOptions().setName("Menú principal"))
                .getByRole(AriaRole.LINK, new Locator.GetByRoleOptions().setName(nombre));
    }

    private static void confirmarCierre(Page page) {
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Cerrar la inscripción")).click();
    }

    @Test
    @UseCase(id = "UC-005", businessRules = { "BR-001", "BR-002" })
    void muestraSoloLosTalleresAbiertosCierraElElegidoYConfirma() {
        Taller elegido = tallerAbierto("Cerámica");
        Taller otro = tallerConFechaLimite("Telar", RelojFijo.HOY);
        tallerConFechaLimite("Vitral", RelojFijo.HOY.minusDays(1));
        Taller yaCerrado = tallerAbierto("Mosaico");
        yaCerrado.cerrar(RelojFijo.HOY);
        tallerRepository.save(yaCerrado);

        // Pasos 1 y 2: el sistema muestra solo los talleres con la inscripción abierta.
        pagina.navigate(url("/talleres/cierre"));
        Locator listado = pagina.getByLabel("Taller");
        assertThat(listado).containsText("Cerámica");
        assertThat(listado).containsText("Telar");
        assertThat(listado).not().containsText("Vitral");
        assertThat(listado).not().containsText("Mosaico");

        // Pasos 3 y 4: el bedel elige el taller y confirma.
        listado.selectOption("Cerámica");
        confirmarCierre(pagina);

        // Paso 5: confirmación, y el taller cerrado sale del listado.
        assertThat(pagina.getByText(CERRADO_OK)).isVisible();
        assertThat(listado).not().containsText("Cerámica");
        assertThat(listado).containsText("Telar");
        assertThat(estado(elegido)).isEqualTo("CERRADO");
        assertThat(estado(otro)).isEqualTo("ABIERTO");
    }

    @Test
    @UseCase(id = "UC-005", scenario = "A1: No se eligió taller", businessRules = { "BR-001" })
    void sinElegirTallerMuestraMensajeYPermiteElegirDeNuevo() {
        Taller taller = tallerAbierto("Cerámica");

        // El bedel confirma sin elegir.
        pagina.navigate(url("/talleres/cierre"));
        confirmarCierre(pagina);

        assertThat(pagina.getByText("Hay que elegir un taller.")).isVisible();
        assertThat(estado(taller)).isEqualTo("ABIERTO");

        // Vuelve al paso 3: elige y confirma.
        pagina.getByLabel("Taller").selectOption("Cerámica");
        confirmarCierre(pagina);

        assertThat(pagina.getByText(CERRADO_OK)).isVisible();
        assertThat(estado(taller)).isEqualTo("CERRADO");
    }

    @Test
    @UseCase(id = "UC-005", scenario = "A2: El taller ya no tiene la inscripción abierta",
            businessRules = { "BR-002" })
    void siVenceLaFechaLimiteAntesDeConfirmarMuestraMensajeYNoCierra() {
        Taller taller = tallerConFechaLimite("Cerámica", RelojFijo.HOY);

        pagina.navigate(url("/talleres/cierre"));
        pagina.getByLabel("Taller").selectOption("Cerámica");

        // Antes de confirmar, la fecha límite del taller queda vencida.
        jdbc.update("UPDATE taller SET fecha_limite_inscripcion = ? WHERE id = ?",
                RelojFijo.HOY.minusDays(1), taller.getId());
        confirmarCierre(pagina);

        assertThat(pagina.getByText(YA_NO_ABIERTA)).isVisible();
        assertThat(estado(taller)).isEqualTo("ABIERTO");
    }

    @Test
    @UseCase(id = "UC-005", scenario = "A2: El taller ya no tiene la inscripción abierta",
            businessRules = { "BR-002", "BR-004" })
    void siElTallerSeCerroEnOtraPestanaMuestraMensajeYSigueCerrado() {
        Taller taller = tallerAbierto("Cerámica");

        pagina.navigate(url("/talleres/cierre"));
        pagina.getByLabel("Taller").selectOption("Cerámica");

        // Antes de confirmar, el mismo taller se cierra desde otra pestaña.
        Page otraPestana = contexto.newPage();
        otraPestana.navigate(url("/talleres/cierre"));
        otraPestana.getByLabel("Taller").selectOption("Cerámica");
        confirmarCierre(otraPestana);
        assertThat(otraPestana.getByText(CERRADO_OK)).isVisible();

        confirmarCierre(pagina);

        assertThat(pagina.getByText(YA_NO_ABIERTA)).isVisible();
        assertThat(estado(taller)).isEqualTo("CERRADO");
    }

    @Test
    @UseCase(id = "UC-005", scenario = "A4: El bedel abandona el cierre")
    void siElBedelAbandonaElCierreSeDescartaLaEleccionYElTallerSigueAbierto() {
        Taller taller = tallerAbierto("Cerámica");

        pagina.navigate(url("/talleres/cierre"));
        pagina.getByLabel("Taller").selectOption("Cerámica");

        // A4: el bedel se va por el menú sin confirmar.
        enlaceDelMenu(pagina, "Inicio").click();
        assertThat(pagina).hasURL(url("/"));

        // Al volver, la elección quedó descartada y el taller se sigue ofreciendo.
        enlaceDelMenu(pagina, "Cerrar la inscripción de un taller").click();

        assertThat(pagina.getByLabel("Taller")).hasValue("");
        assertThat(pagina.getByLabel("Taller")).containsText("Cerámica");
        assertThat(pagina.getByText(CERRADO_OK)).not().isVisible();
        assertThat(estado(taller)).isEqualTo("ABIERTO");
    }

    @Test
    @UseCase(id = "UC-005")
    void laBarraLateralLlevaAlCierreDesdeCualquierPantalla() {
        for (String ruta : new String[] { "/", "/talleres/nuevo", "/inscripciones/nueva",
                "/inscripciones/cancelar", "/talleres" }) {
            pagina.navigate(url(ruta));

            enlaceDelMenu(pagina, "Cerrar la inscripción de un taller").click();

            assertThat(pagina).hasURL(url("/talleres/cierre"));
            assertThat(pagina.getByRole(AriaRole.HEADING,
                    new Page.GetByRoleOptions().setName("Cerrar la inscripción de un taller"))).isVisible();
        }

        // ADR-012: el botón va entre cancelar y consultar, y queda marcado como activo.
        assertThat(pagina.getByRole(AriaRole.NAVIGATION).getByRole(AriaRole.LINK)).hasText(new String[] {
                "Inicio", "Dar de alta un taller", "Editar un taller", "Inscribir un participante",
                "Cancelar una inscripción", "Cerrar la inscripción de un taller", "Consultar inscriptos" });
        assertThat(enlaceDelMenu(pagina, "Cerrar la inscripción de un taller"))
                .hasClass("btn btn-primary mb-2");
    }

    @Test
    @UseCase(id = "UC-005", businessRules = { "BR-004" })
    void elTallerCerradoDejaDeOfrecerseAlInscribir() {
        tallerAbierto("Cerámica");
        tallerAbierto("Telar");

        // Antes del cierre, el taller se ofrece para inscribir.
        pagina.navigate(url("/inscripciones/nueva"));
        assertThat(pagina.getByLabel("Taller")).containsText("Cerámica");

        enlaceDelMenu(pagina, "Cerrar la inscripción de un taller").click();
        pagina.getByLabel("Taller").selectOption("Cerámica");
        confirmarCierre(pagina);
        assertThat(pagina.getByText(CERRADO_OK)).isVisible();

        enlaceDelMenu(pagina, "Inscribir un participante").click();

        assertThat(pagina.getByLabel("Taller")).containsText("Telar");
        assertThat(pagina.getByLabel("Taller")).not().containsText("Cerámica");
    }
}
