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
class UC002InscribirUnParticipanteIT {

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

    private void abrirFormulario() {
        pagina.navigate("http://localhost:" + puerto + "/inscripciones/nueva");
    }

    private void completar(String nombre, String documento) {
        pagina.getByLabel("Nombre").fill(nombre);
        pagina.getByLabel("Documento").fill(documento);
    }

    private void confirmar() {
        pagina.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Inscribir")).click();
    }

    @Test
    @UseCase(id = "UC-002", businessRules = { "BR-001", "BR-004" })
    void inscribeAlParticipanteYMuestraLaConfirmacion() {
        Taller taller = taller("Cerámica", 5);

        // Pasos 1 y 2: el bedel solicita inscribir y el sistema muestra los talleres abiertos.
        abrirFormulario();
        assertThat(pagina.getByRole(AriaRole.HEADING)).containsText("Inscribir un participante");
        assertThat(pagina.getByLabel("Taller")).containsText("Cerámica");

        // Pasos 3 y 4: elige el taller, ingresa los datos y confirma.
        pagina.getByLabel("Taller").selectOption("Cerámica");
        completar("Ana Pérez", "30111222");
        confirmar();

        // Paso 5: confirmación y formulario vacío.
        assertThat(pagina.getByText("Participante inscripto.")).isVisible();
        assertThat(pagina.getByLabel("Nombre")).hasValue("");
        assertThat(pagina.getByLabel("Documento")).hasValue("");

        var inscripciones = inscripcionRepository.findByTallerAndEstadoOrderByIdAsc(taller, EstadoInscripcion.VIGENTE);
        assertThat(inscripciones).hasSize(1);
        assertThat(inscripciones.get(0).getNombre()).isEqualTo("Ana Pérez");
        assertThat(inscripciones.get(0).getDocumento()).isEqualTo("30111222");
    }

    @Test
    @UseCase(id = "UC-002", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-001" })
    void sinNombreMuestraMensajeYConservaElDocumento() {
        taller("Cerámica", 5);

        abrirFormulario();
        completar("", "30111222");
        confirmar();

        assertThat(pagina.getByText("El nombre es obligatorio.")).isVisible();
        assertThat(pagina.getByLabel("Documento")).hasValue("30111222");
        assertThat(inscripcionRepository.count()).isZero();

        // Use case continues at step 3: corrige el dato y la inscripción se concreta.
        pagina.getByLabel("Nombre").fill("Ana Pérez");
        confirmar();
        assertThat(pagina.getByText("Participante inscripto.")).isVisible();
        assertThat(inscripcionRepository.count()).isEqualTo(1);
    }

    @Test
    @UseCase(id = "UC-002", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-001" })
    void sinDocumentoMuestraMensajeYConservaElNombre() {
        taller("Cerámica", 5);

        abrirFormulario();
        completar("Ana Pérez", "");
        confirmar();

        assertThat(pagina.getByText("El documento es obligatorio.")).isVisible();
        assertThat(pagina.getByLabel("Nombre")).hasValue("Ana Pérez");
        assertThat(inscripcionRepository.count()).isZero();
    }

    @Test
    @UseCase(id = "UC-002", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-007" })
    void conLetrasEnElDocumentoMuestraMensajeYConservaLosDatos() {
        taller("Cerámica", 5);
        Taller elegido = taller("Telar", 5);

        abrirFormulario();
        pagina.getByLabel("Taller").selectOption("Telar");
        completar("Ana Pérez", "30ABC222");
        confirmar();

        assertThat(pagina.getByText("El documento admite solo números, entre 7 y 9 dígitos.")).isVisible();
        assertThat(pagina.getByLabel("Taller")).hasValue(elegido.getId().toString());
        assertThat(pagina.getByLabel("Nombre")).hasValue("Ana Pérez");
        assertThat(pagina.getByLabel("Documento")).hasValue("30ABC222");
        assertThat(inscripcionRepository.count()).isZero();
    }

    @Test
    @UseCase(id = "UC-002", businessRules = { "BR-008" })
    void elNombreEnMinusculasSeVeConMayusculaInicialAlCancelar() {
        taller("Cerámica", 5);

        abrirFormulario();
        completar("ana pérez", "30111222");
        confirmar();
        assertThat(pagina.getByText("Participante inscripto.")).isVisible();

        pagina.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Cancelar una inscripción")).click();

        assertThat(pagina.getByLabel("Inscripción")).containsText("Cerámica - Ana Pérez - 30111222");
    }

    @Test
    @UseCase(id = "UC-002", scenario = "A2: Cupo completo", businessRules = { "BR-002" })
    void conCupoCompletoMuestraMensajeYNoInscribe() {
        Taller taller = taller("Cerámica", 1);

        abrirFormulario();
        completar("Ana Pérez", "30111222");
        confirmar();
        assertThat(pagina.getByText("Participante inscripto.")).isVisible();

        completar("Luis Gómez", "30333444");
        confirmar();

        assertThat(pagina.getByText("El taller ya no tiene lugar.")).isVisible();
        var inscripciones = inscripcionRepository.findByTallerAndEstadoOrderByIdAsc(taller, EstadoInscripcion.VIGENTE);
        assertThat(inscripciones).hasSize(1);
        assertThat(inscripciones.get(0).getDocumento()).isEqualTo("30111222");
    }

    @Test
    @UseCase(id = "UC-002", scenario = "A3: Documento ya inscripto", businessRules = { "BR-003" })
    void conDocumentoYaInscriptoMuestraMensajeYNoInscribe() {
        Taller taller = taller("Cerámica", 5);

        abrirFormulario();
        completar("Ana Pérez", "30111222");
        confirmar();
        assertThat(pagina.getByText("Participante inscripto.")).isVisible();

        completar("Otra Persona", "30111222");
        confirmar();

        assertThat(pagina.getByText("La persona ya está inscripta en el taller.")).isVisible();
        var inscripciones = inscripcionRepository.findByTallerAndEstadoOrderByIdAsc(taller, EstadoInscripcion.VIGENTE);
        assertThat(inscripciones).hasSize(1);
        assertThat(inscripciones.get(0).getNombre()).isEqualTo("Ana Pérez");
    }

    @Test
    @UseCase(id = "UC-002", scenario = "A5: El bedel abandona la inscripción")
    void abandonarDescartaLosDatosIngresados() {
        taller("Cerámica", 5);

        abrirFormulario();
        completar("Ana Pérez", "30111222");

        // El bedel no confirma y se va a otra opción del menú; al volver el formulario está vacío.
        pagina.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Inicio")).click();
        pagina.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Inscribir un participante")).click();

        assertThat(pagina.getByLabel("Nombre")).hasValue("");
        assertThat(pagina.getByLabel("Documento")).hasValue("");
        assertThat(inscripcionRepository.count()).isZero();
    }
}
