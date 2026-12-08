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
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(RelojFijo.class)
class UC001DarDeAltaUnTallerIT {

    private static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("dd/MM/uuuu");

    private static final LocalDate INICIO = RelojFijo.HOY.plusDays(10);

    private static final LocalDate LIMITE = RelojFijo.HOY.plusDays(5);

    private static final String INICIO_TEXTO = INICIO.format(FORMATO_FECHA);

    private static final String LIMITE_TEXTO = LIMITE.format(FORMATO_FECHA);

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
        // Las inscripciones primero: la clave foránea apunta al taller.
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

    private void completar(String nombre, String inicio, String limite, String cupo) {
        pagina.getByLabel("Nombre").fill(nombre);
        pagina.getByLabel("Fecha de inicio").fill(inicio);
        pagina.getByLabel("Fecha límite de inscripción").fill(limite);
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
        assertThat(pagina.getByLabel("Fecha de inicio")).isVisible();
        assertThat(pagina.getByLabel("Fecha límite de inscripción")).isVisible();
        assertThat(pagina.getByLabel("Cupo")).isVisible();

        // Pasos 3 y 4: ingresa nombre, fechas y cupo, y confirma el alta.
        completar("Cerámica", INICIO_TEXTO, LIMITE_TEXTO, "5");
        confirmar();

        // Paso 5: el sistema da de alta el taller y muestra la confirmación.
        assertThat(pagina.getByText("Taller dado de alta.")).isVisible();
        assertThat(pagina.getByLabel("Nombre")).hasValue("");
        assertThat(pagina.getByLabel("Fecha de inicio")).hasValue("");
        assertThat(pagina.getByLabel("Fecha límite de inscripción")).hasValue("");
        assertThat(pagina.getByLabel("Cupo")).hasValue("");

        List<Taller> talleres = talleres();
        assertThat(talleres).hasSize(1);
        Taller taller = talleres.get(0);
        assertThat(taller.getNombre()).isEqualTo("Cerámica");

        // Postcondición: queda con su fecha de inicio, fecha límite y cupo.
        LocalDate fechaGuardada = jdbc.queryForObject(
                "select fecha from taller where id = ?", LocalDate.class, taller.getId());
        LocalDate limiteGuardada = jdbc.queryForObject(
                "select fecha_limite_inscripcion from taller where id = ?", LocalDate.class, taller.getId());
        Integer cupoGuardado = jdbc.queryForObject(
                "select cupo from taller where id = ?", Integer.class, taller.getId());
        assertThat(fechaGuardada).isEqualTo(INICIO);
        assertThat(limiteGuardada).isEqualTo(LIMITE);
        assertThat(cupoGuardado).isEqualTo(5);

        // BR-003: nace abierto y puede recibir inscripciones.
        assertThat(taller.inscripcionAbierta(RelojFijo.HOY)).isTrue();
        assertThat(taller.inscribir("Ana Pérez", "30111222", 0, false)).isNotNull();
    }

    @Test
    @UseCase(id = "UC-001", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-001" })
    void fechaLimiteVaciaMuestraMensajeYConservaLosDatos() {
        abrirFormulario();
        completar("Cerámica", INICIO_TEXTO, "", "5");
        confirmar();

        assertThat(pagina.getByText("La fecha límite de inscripción se carga con formato dd/mm/aaaa."))
                .isVisible();
        assertThat(pagina.getByLabel("Nombre")).hasValue("Cerámica");
        assertThat(pagina.getByLabel("Fecha de inicio")).hasValue(INICIO_TEXTO);
        assertThat(pagina.getByLabel("Cupo")).hasValue("5");
        assertThat(talleres()).isEmpty();

        // Use case continues at step 3: corrige el dato y el alta se concreta.
        pagina.getByLabel("Fecha límite de inscripción").fill(LIMITE_TEXTO);
        confirmar();
        assertThat(pagina.getByText("Taller dado de alta.")).isVisible();
        assertThat(talleres()).hasSize(1);
    }

    @Test
    @UseCase(id = "UC-001", scenario = "A2: El bedel abandona el alta")
    void abandonarDescartaLosDatosYNoDaDeAltaNada() {
        // El bedel completa el formulario y no confirma.
        abrirFormulario();
        completar("Cerámica", INICIO_TEXTO, LIMITE_TEXTO, "5");

        // Se va a otra opción del menú y vuelve al alta: el formulario está vacío.
        pagina.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Inicio")).click();
        pagina.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Dar de alta un taller")).click();

        assertThat(pagina.getByLabel("Nombre")).hasValue("");
        assertThat(pagina.getByLabel("Fecha de inicio")).hasValue("");
        assertThat(pagina.getByLabel("Fecha límite de inscripción")).hasValue("");
        assertThat(pagina.getByLabel("Cupo")).hasValue("");
        assertThat(talleres()).isEmpty();
    }
}
