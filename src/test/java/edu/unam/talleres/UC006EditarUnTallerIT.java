package edu.unam.talleres;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.SelectOption;
import edu.unam.talleres.modelo.EstadoInscripcion;
import edu.unam.talleres.modelo.EstadoTaller;
import edu.unam.talleres.modelo.Inscripcion;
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

/**
 * UC-006 en el navegador, con el reloj fijo (ADR-010): el flujo principal corrige
 * el taller elegido y cada alternativo vuelve al formulario con su mensaje. Las
 * fechas de alta salen de {@link RelojFijo#HOY} para que no dependan del día.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(RelojFijo.class)
class UC006EditarUnTallerIT {

    private static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("dd/MM/uuuu");

    private static final LocalDate HOY = RelojFijo.HOY;

    private static final LocalDate ALTA = HOY.minusDays(10);

    private static final String EDITADO_OK = "Taller editado.";

    private static final String NO_ENCONTRADO = "No se encontró el taller.";

    private static final String CUPO_BAJO = "El cupo no puede ser menor que la cantidad de inscripciones vigentes.";

    private static final String TALLER_CAMBIO = "El taller cambió y la edición no quedó hecha.";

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

    private static String enFormato(LocalDate fecha) {
        return fecha.format(FORMATO_FECHA);
    }

    private Taller tallerAbierto(String nombre) {
        return tallerRepository.save(new Taller(nombre, HOY.plusDays(10), HOY.plusDays(5), 5, ALTA));
    }

    private Taller tallerCerrado(String nombre) {
        Taller taller = tallerAbierto(nombre);
        taller.cerrar(HOY);
        return tallerRepository.save(taller);
    }

    private Inscripcion inscribir(Taller taller, String nombre, String documento) {
        return inscripcionRepository.save(new Inscripcion(taller, nombre, documento));
    }

    private Inscripcion cancelar(Taller taller, String nombre, String documento) {
        Inscripcion inscripcion = new Inscripcion(taller, nombre, documento);
        inscripcion.cancelar();
        return inscripcionRepository.save(inscripcion);
    }

    private Taller recargar(Taller taller) {
        return tallerRepository.findById(taller.getId()).orElseThrow();
    }

    private String url(String ruta) {
        return "http://localhost:" + puerto + ruta;
    }

    private void abrirSeleccion() {
        pagina.navigate(url("/talleres/edicion"));
    }

    private void elegirTaller(String etiqueta) {
        pagina.getByLabel("Taller").selectOption(new SelectOption().setLabel(etiqueta));
        pagina.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Elegir taller")).click();
    }

    private void guardar() {
        pagina.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Guardar cambios")).click();
    }

    @Test
    @UseCase(id = "UC-006", businessRules = { "BR-001", "BR-004" })
    void muestraLosTalleresEditaElElegidoYConservaInscripcionesYEstado() {
        Taller elegido = tallerAbierto("Cerámica");
        inscribir(elegido, "Ana Pérez", "30111222");
        cancelar(elegido, "Luis Gómez", "30333444");
        Taller cerrado = tallerCerrado("Telar");

        // Pasos 1 y 2: el sistema muestra todos los talleres, abiertos y cerrados, con su estado.
        abrirSeleccion();
        assertThat(pagina.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("Editar un taller")))
                .isVisible();
        Locator listado = pagina.getByLabel("Taller");
        assertThat(listado).containsText("Cerámica (Abierto)");
        assertThat(listado).containsText("Telar (Cerrado)");

        // Pasos 3 y 4: elige el taller y el formulario muestra sus datos actuales.
        elegirTaller("Cerámica (Abierto)");
        assertThat(pagina.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("Datos del taller")))
                .isVisible();
        assertThat(pagina.getByLabel("Nombre")).hasValue("Cerámica");
        assertThat(pagina.getByLabel("Fecha de inicio")).hasValue(enFormato(HOY.plusDays(10)));
        assertThat(pagina.getByLabel("Fecha límite de inscripción")).hasValue(enFormato(HOY.plusDays(5)));
        assertThat(pagina.getByLabel("Cupo")).hasValue("5");

        // Pasos 5 a 7: corrige, confirma y el sistema guarda y muestra la confirmación.
        pagina.getByLabel("Nombre").fill("Cerámica y Mosaico");
        pagina.getByLabel("Fecha de inicio").fill(enFormato(HOY.plusDays(20)));
        pagina.getByLabel("Fecha límite de inscripción").fill(enFormato(HOY.plusDays(8)));
        pagina.getByLabel("Cupo").fill("6");
        guardar();

        assertThat(pagina.getByText(EDITADO_OK)).isVisible();
        assertThat(pagina.getByLabel("Nombre")).hasValue("Cerámica y Mosaico");
        assertThat(pagina.getByLabel("Fecha de inicio")).hasValue(enFormato(HOY.plusDays(20)));
        assertThat(pagina.getByLabel("Cupo")).hasValue("6");

        Taller actual = recargar(elegido);
        assertThat(actual.getNombre()).isEqualTo("Cerámica y Mosaico");
        assertThat(actual.getFecha()).isEqualTo(HOY.plusDays(20));
        assertThat(actual.getFechaLimiteInscripcion()).isEqualTo(HOY.plusDays(8));
        assertThat(actual.getCupo()).isEqualTo(6);
        // BR-001 y BR-004: el estado y la fecha de alta no se editan.
        assertThat(actual.getEstado()).isEqualTo(EstadoTaller.ABIERTO);
        assertThat(actual.getFechaAlta()).isEqualTo(ALTA);
        // BR-004: las inscripciones vigentes siguen vigentes y las canceladas siguen canceladas.
        assertThat(inscripcionRepository.countByTallerAndEstado(elegido, EstadoInscripcion.VIGENTE)).isEqualTo(1);
        assertThat(inscripcionRepository.countByTallerAndEstado(elegido, EstadoInscripcion.CANCELADA)).isEqualTo(1);
        // Ningún otro taller cambia.
        assertThat(recargar(cerrado).getNombre()).isEqualTo("Telar");
    }

    @Test
    @UseCase(id = "UC-006", businessRules = { "BR-001", "BR-004", "BR-005" })
    void editaUnTallerCerradoConFechaLimiteEnElPasadoSinCambiarSuEstado() {
        Taller cerrado = tallerCerrado("Cerámica");
        LocalDate fechaAlta = cerrado.getFechaAlta();

        abrirSeleccion();
        elegirTaller("Cerámica (Cerrado)");
        // BR-005: la fecha límite puede quedar en el pasado si sigue siendo posterior a la de alta.
        pagina.getByLabel("Fecha límite de inscripción").fill(enFormato(HOY.minusDays(1)));
        guardar();

        assertThat(pagina.getByText(EDITADO_OK)).isVisible();
        // BR-001 y BR-004: el taller sigue cerrado en el listado y la edición no lo reabre.
        assertThat(pagina.getByLabel("Taller")).containsText("Cerámica (Cerrado)");

        Taller actual = recargar(cerrado);
        assertThat(actual.getFechaLimiteInscripcion()).isEqualTo(HOY.minusDays(1));
        assertThat(actual.getEstado()).isEqualTo(EstadoTaller.CERRADO);
        assertThat(actual.getFechaAlta()).isEqualTo(fechaAlta);
    }

    @Test
    @UseCase(id = "UC-006", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-002" })
    void conNombreFaltanteMuestraElMensajeYConservaElRestoDeLosDatos() {
        Taller taller = tallerAbierto("Cerámica");

        abrirSeleccion();
        elegirTaller("Cerámica (Abierto)");
        pagina.getByLabel("Nombre").fill("");
        pagina.getByLabel("Fecha de inicio").fill(enFormato(HOY.plusDays(20)));
        pagina.getByLabel("Fecha límite de inscripción").fill(enFormato(HOY.plusDays(8)));
        pagina.getByLabel("Cupo").fill("6");
        guardar();

        // A1: no se guarda, se indica qué dato falta y no se pierden los datos ingresados.
        assertThat(pagina.getByText("El nombre es obligatorio.")).isVisible();
        assertThat(pagina.getByLabel("Fecha de inicio")).hasValue(enFormato(HOY.plusDays(20)));
        assertThat(pagina.getByLabel("Fecha límite de inscripción")).hasValue(enFormato(HOY.plusDays(8)));
        assertThat(pagina.getByLabel("Cupo")).hasValue("6");

        Taller actual = recargar(taller);
        assertThat(actual.getNombre()).isEqualTo("Cerámica");
        assertThat(actual.getFecha()).isEqualTo(HOY.plusDays(10));
        assertThat(actual.getFechaLimiteInscripcion()).isEqualTo(HOY.plusDays(5));
        assertThat(actual.getCupo()).isEqualTo(5);

        // Use case continues at step 5: corrige el nombre y la edición se concreta.
        pagina.getByLabel("Nombre").fill("Cerámica corregida");
        guardar();
        assertThat(pagina.getByText(EDITADO_OK)).isVisible();
        assertThat(recargar(taller).getNombre()).isEqualTo("Cerámica corregida");
    }

    @Test
    @UseCase(id = "UC-006", scenario = "A2: El cupo queda por debajo de las inscripciones vigentes",
            businessRules = { "BR-003" })
    void siElCupoQuedaPorDebajoDeLasInscripcionesVigentesMuestraElMensajeYNoGuarda() {
        Taller taller = tallerAbierto("Cerámica");
        inscribir(taller, "Ana Pérez", "30111222");
        inscribir(taller, "Luis Gómez", "30333444");

        abrirSeleccion();
        elegirTaller("Cerámica (Abierto)");
        pagina.getByLabel("Cupo").fill("1");
        guardar();

        assertThat(pagina.getByText(CUPO_BAJO)).isVisible();
        // A2: el cupo ingresado se conserva pero la edición no se guarda.
        assertThat(pagina.getByLabel("Cupo")).hasValue("1");
        assertThat(recargar(taller).getCupo()).isEqualTo(5);
        assertThat(inscripcionRepository.countByTallerAndEstado(taller, EstadoInscripcion.VIGENTE)).isEqualTo(2);
    }

    @Test
    @UseCase(id = "UC-006", scenario = "A3: El taller cambió durante la edición")
    void siElTallerCambioDuranteLaEdicionMuestraElMensajeYNoGuarda() {
        Taller taller = tallerAbierto("Cerámica");

        abrirSeleccion();
        elegirTaller("Cerámica (Abierto)");

        // Otro movimiento cambia el taller después de que el bedel abrió el formulario.
        Taller otro = recargar(taller);
        otro.editar("Cerámica ya corregida", HOY.plusDays(12), HOY.plusDays(6), 4, 0);
        tallerRepository.save(otro);

        pagina.getByLabel("Nombre").fill("Cerámica desde el formulario");
        guardar();

        // A3: el caso termina y no se guarda la edición; queda lo que ya estaba.
        assertThat(pagina.getByText(TALLER_CAMBIO)).isVisible();
        assertThat(pagina.getByLabel("Nombre")).hasCount(0);

        Taller actual = recargar(taller);
        assertThat(actual.getNombre()).isEqualTo("Cerámica ya corregida");
        assertThat(actual.getFecha()).isEqualTo(HOY.plusDays(12));
        assertThat(actual.getFechaLimiteInscripcion()).isEqualTo(HOY.plusDays(6));
        assertThat(actual.getCupo()).isEqualTo(4);
    }

    @Test
    @UseCase(id = "UC-006", scenario = "A4: El taller elegido no existe")
    void siElTallerNoExisteMuestraElMensajeYNoCambiaNada() {
        Taller taller = tallerAbierto("Cerámica");

        pagina.navigate(url("/talleres/edicion?tallerId=999999"));

        // A4: se informa que no se encontró el taller, se sigue ofreciendo la selección y el caso termina.
        assertThat(pagina.getByText(NO_ENCONTRADO)).isVisible();
        assertThat(pagina.getByLabel("Taller")).containsText("Cerámica (Abierto)");
        assertThat(pagina.getByLabel("Nombre")).hasCount(0);

        Taller actual = recargar(taller);
        assertThat(actual.getNombre()).isEqualTo("Cerámica");
        assertThat(actual.getCupo()).isEqualTo(5);
    }

    @Test
    @UseCase(id = "UC-006", scenario = "A5: El bedel abandona la edición")
    void siElBedelAbandonaLaEdicionNoSeGuardaNingunCambio() {
        Taller taller = tallerAbierto("Cerámica");

        abrirSeleccion();
        elegirTaller("Cerámica (Abierto)");
        pagina.getByLabel("Nombre").fill("Cerámica corregida");
        pagina.getByLabel("Cupo").fill("2");

        // A5: el bedel no guarda y vuelve a la selección; los cambios se descartan.
        pagina.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Cancelar").setExact(true)).click();

        assertThat(pagina.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("Editar un taller")))
                .isVisible();
        assertThat(pagina.getByLabel("Nombre")).hasCount(0);
        assertThat(pagina.getByLabel("Taller")).containsText("Cerámica (Abierto)");

        Taller actual = recargar(taller);
        assertThat(actual.getNombre()).isEqualTo("Cerámica");
        assertThat(actual.getCupo()).isEqualTo(5);
    }
}
