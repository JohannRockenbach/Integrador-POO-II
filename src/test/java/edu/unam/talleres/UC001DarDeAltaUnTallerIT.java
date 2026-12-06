package edu.unam.talleres;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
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
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class UC001DarDeAltaUnTallerIT {

    private static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("dd/MM/uuuu");

    private static final String FECHA_FUTURA = LocalDate.now().plusDays(10).format(FORMATO_FECHA);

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

    private void abrirFormulario() {
        pagina.navigate("http://localhost:" + puerto + "/talleres/nuevo");
    }

    private void completar(String nombre, String fecha, String cupo) {
        pagina.getByLabel("Nombre").fill(nombre);
        pagina.getByLabel("Fecha").fill(fecha);
        pagina.getByLabel("Cupo").fill(cupo);
    }

    private void confirmar() {
        pagina.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Dar de alta")).click();
    }

    private List<Taller> talleres() {
        return tallerRepository.findAllByOrderByIdAsc();
    }

    @Test
    @UseCase(id = "UC-001", businessRules = { "BR-001", "BR-003" })
    void daDeAltaElTallerAbiertoYConfirma() {
        // Pasos 1 y 2: el bedel solicita dar de alta un taller y el sistema muestra el formulario.
        abrirFormulario();
        assertThat(pagina.getByRole(AriaRole.HEADING)).containsText("Dar de alta un taller");
        assertThat(pagina.getByLabel("Nombre")).isVisible();
        assertThat(pagina.getByLabel("Fecha")).isVisible();
        assertThat(pagina.getByLabel("Cupo")).isVisible();

        // Pasos 3 y 4: ingresa el nombre, la fecha y el cupo, y confirma el alta.
        completar("Cerámica", FECHA_FUTURA, "5");
        confirmar();

        // Paso 5: el sistema da de alta el taller y muestra la confirmación.
        assertThat(pagina.getByText("Taller dado de alta.")).isVisible();
        assertThat(pagina.getByLabel("Nombre")).hasValue("");
        assertThat(pagina.getByLabel("Fecha")).hasValue("");
        assertThat(pagina.getByLabel("Cupo")).hasValue("");

        List<Taller> talleres = talleres();
        assertThat(talleres).hasSize(1);
        Taller taller = talleres.get(0);
        assertThat(taller.getNombre()).isEqualTo("Cerámica");

        LocalDate fechaGuardada = jdbc.queryForObject(
                "select fecha from taller where id = ?", LocalDate.class, taller.getId());
        Integer cupoGuardado = jdbc.queryForObject(
                "select cupo from taller where id = ?", Integer.class, taller.getId());
        assertThat(fechaGuardada).isEqualTo(LocalDate.parse(FECHA_FUTURA, FORMATO_FECHA));
        assertThat(cupoGuardado).isEqualTo(5);

        // BR-003: el taller nace abierto y puede recibir inscripciones.
        assertThat(taller.inscribir("Ana Pérez", "30111222", 0, false)).isNotNull();
    }

    @Test
    @UseCase(id = "UC-001", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-001" })
    void sinNombreMuestraMensajeYConservaFechaYCupo() {
        abrirFormulario();
        completar("", FECHA_FUTURA, "5");
        confirmar();

        assertThat(pagina.getByText("El nombre es obligatorio.")).isVisible();
        assertThat(pagina.getByLabel("Fecha")).hasValue(FECHA_FUTURA);
        assertThat(pagina.getByLabel("Cupo")).hasValue("5");
        assertThat(talleres()).isEmpty();

        // Use case continues at step 3: corrige el dato y el alta se concreta.
        pagina.getByLabel("Nombre").fill("Cerámica");
        confirmar();
        assertThat(pagina.getByText("Taller dado de alta.")).isVisible();
        assertThat(talleres()).hasSize(1);
    }

    @Test
    @UseCase(id = "UC-001", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-001" })
    void sinFechaMuestraMensajeYConservaNombreYCupo() {
        abrirFormulario();
        completar("Cerámica", "", "5");
        confirmar();

        assertThat(pagina.getByText("La fecha se carga con formato dd/mm/aaaa.")).isVisible();
        assertThat(pagina.getByLabel("Nombre")).hasValue("Cerámica");
        assertThat(pagina.getByLabel("Cupo")).hasValue("5");
        assertThat(talleres()).isEmpty();
    }

    @Test
    @UseCase(id = "UC-001", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-001" })
    void conFechaDeHoyMuestraMensajeYConservaLosDatos() {
        String hoy = LocalDate.now().format(FORMATO_FECHA);

        abrirFormulario();
        completar("Cerámica", hoy, "5");
        confirmar();

        assertThat(pagina.getByText("La fecha debe ser posterior a la fecha actual.")).isVisible();
        assertThat(pagina.getByLabel("Nombre")).hasValue("Cerámica");
        assertThat(pagina.getByLabel("Fecha")).hasValue(hoy);
        assertThat(pagina.getByLabel("Cupo")).hasValue("5");
        assertThat(talleres()).isEmpty();
    }

    @Test
    @UseCase(id = "UC-001", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-001" })
    void conFechaEnOtroFormatoMuestraMensajeYConservaLosDatos() {
        String fechaIso = LocalDate.now().plusDays(10).toString();

        abrirFormulario();
        completar("Cerámica", fechaIso, "5");
        confirmar();

        assertThat(pagina.getByText("La fecha se carga con formato dd/mm/aaaa.")).isVisible();
        assertThat(pagina.getByLabel("Nombre")).hasValue("Cerámica");
        assertThat(pagina.getByLabel("Fecha")).hasValue(fechaIso);
        assertThat(pagina.getByLabel("Cupo")).hasValue("5");
        assertThat(talleres()).isEmpty();
    }

    @Test
    @UseCase(id = "UC-001", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-002" })
    void conCupoNoNumericoMuestraMensajeYConservaLosDatos() {
        abrirFormulario();
        completar("Cerámica", FECHA_FUTURA, "abc");
        confirmar();

        assertThat(pagina.getByText(
                "El cupo debe ser un número entero mayor que cero y menor o igual a cien.")).isVisible();
        assertThat(pagina.getByLabel("Nombre")).hasValue("Cerámica");
        assertThat(pagina.getByLabel("Fecha")).hasValue(FECHA_FUTURA);
        assertThat(pagina.getByLabel("Cupo")).hasValue("abc");
        assertThat(talleres()).isEmpty();
    }

    @Test
    @UseCase(id = "UC-001", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-002" })
    void conCupoFueraDeRangoMuestraMensajeYNoDaDeAlta() {
        for (String cupo : List.of("0", "101", "-3")) {
            abrirFormulario();
            completar("Cerámica", FECHA_FUTURA, cupo);
            confirmar();

            assertThat(pagina.getByText(
                    "El cupo debe ser un número entero mayor que cero y menor o igual a cien.")).isVisible();
            assertThat(pagina.getByLabel("Nombre")).hasValue("Cerámica");
            assertThat(pagina.getByLabel("Fecha")).hasValue(FECHA_FUTURA);
            assertThat(pagina.getByLabel("Cupo")).hasValue(cupo);
            assertThat(talleres()).isEmpty();
        }
    }

    @Test
    @UseCase(id = "UC-001", scenario = "A2: El bedel abandona el alta")
    void abandonarDescartaLosDatosYNoDaDeAltaNada() {
        // El bedel completa el formulario y no confirma.
        abrirFormulario();
        completar("Cerámica", FECHA_FUTURA, "5");

        // Se va a otra opción del menú y vuelve al alta: el formulario está vacío.
        pagina.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Inicio")).click();
        pagina.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Dar de alta un taller")).click();

        assertThat(pagina.getByLabel("Nombre")).hasValue("");
        assertThat(pagina.getByLabel("Fecha")).hasValue("");
        assertThat(pagina.getByLabel("Cupo")).hasValue("");
        assertThat(talleres()).isEmpty();
    }
}
