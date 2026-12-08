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
 * UC-007 en el navegador, con el reloj fijo (ADR-010): el flujo principal muestra
 * los indicadores y un taller en cada estado, y A1 la portada sin talleres. Las
 * fechas salen de {@link RelojFijo#HOY} para que no dependan del día.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(RelojFijo.class)
class UC007ConsultarElResumenDeTalleresIT {

    private static final LocalDate HOY = RelojFijo.HOY;

    private static final LocalDate ALTA = HOY.minusDays(10);

    private static final String SIN_TALLERES = "Todavía no hay talleres cargados.";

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

    private Taller taller(String nombre, LocalDate fechaLimite, int cupo) {
        return tallerRepository.save(new Taller(nombre, fechaLimite.plusDays(1), fechaLimite, cupo, ALTA));
    }

    private void inscribir(Taller taller, String nombre, String documento) {
        inscripcionRepository.save(new Inscripcion(taller, nombre, documento));
    }

    private void cancelar(Taller taller, String nombre, String documento) {
        Inscripcion inscripcion = new Inscripcion(taller, nombre, documento);
        inscripcion.cancelar();
        inscripcionRepository.save(inscripcion);
    }

    private void abrirInicio() {
        pagina.navigate("http://localhost:" + puerto + "/");
    }

    private Locator titulo(String nombre) {
        return pagina.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName(nombre));
    }

    private void afirmarIndicador(String nombre, int valor) {
        Locator indicador = pagina
                .getByRole(AriaRole.REGION, new Page.GetByRoleOptions().setName("Resumen de talleres"))
                .getByRole(AriaRole.ARTICLE)
                .filter(new Locator.FilterOptions().setHas(titulo(nombre)));
        assertThat(indicador.getByText(String.valueOf(valor), new Locator.GetByTextOptions().setExact(true)))
                .isVisible();
    }

    private static void afirmarFila(Locator fila, String... celdas) {
        assertThat(fila.getByRole(AriaRole.CELL)).hasText(celdas);
    }

    @Test
    @UseCase(id = "UC-007", businessRules = { "BR-001", "BR-002", "BR-003", "BR-004", "BR-005", "BR-006", "BR-007" })
    void muestraLosIndicadoresYUnTallerEnCadaEstado() {
        // El orden de alta no es el de la tabla.
        Taller abierto = taller("Cerámica", HOY.plusDays(20), 10);
        Taller vencido = taller("Telar", HOY.minusDays(1), 8);
        Taller porCerrar = taller("Bordado", HOY.plusDays(3), 5);
        inscribir(abierto, "Ana Pérez", "30111222");
        cancelar(abierto, "Luis Gómez", "30333444");
        inscribir(porCerrar, "Marta Ruiz", "28444555");
        inscribir(porCerrar, "Juan Sosa", "33222111");
        inscribir(vencido, "Pedro Díaz", "31555666");

        // Paso 1: el bedel abre la pantalla de inicio.
        abrirInicio();

        // Paso 2: los tres indicadores.
        afirmarIndicador("Talleres abiertos", 2);
        afirmarIndicador("Inscriptos vigentes", 4);
        afirmarIndicador("Próximos cierres", 1);

        // Paso 3: la tabla, primero los de inscripción abierta por fecha límite y después los cerrados.
        assertThat(titulo("Estado de los talleres")).isVisible();
        Locator tabla = pagina.getByRole(AriaRole.TABLE);
        Locator filas = tabla.getByRole(AriaRole.ROW);
        assertThat(filas).hasCount(4);
        // Playwright da el rol de celda a los encabezados de esta tabla.
        afirmarFila(filas.nth(0), "Taller", "Fecha límite", "Cupo", "Estado");
        afirmarFila(filas.nth(1), "Bordado", "09/12/2026", "2 / 5", "Cierra pronto");
        afirmarFila(filas.nth(2), "Cerámica", "26/12/2026", "1 / 10", "Abierto");
        afirmarFila(filas.nth(3), "Telar", "05/12/2026", "1 / 8", "Cerrado");
        assertThat(pagina.getByText(SIN_TALLERES)).hasCount(0);

        // BR-007: mostrarlo como Cerrado no cambia el taller vencido ni las inscripciones.
        assertThat(tallerRepository.findById(vencido.getId()).orElseThrow().getEstado())
                .isEqualTo(EstadoTaller.ABIERTO);
        assertThat(inscripcionRepository.countByTallerAndEstado(abierto, EstadoInscripcion.CANCELADA)).isEqualTo(1);
        assertThat(inscripcionRepository.countByTallerAndEstado(porCerrar, EstadoInscripcion.VIGENTE)).isEqualTo(2);
    }

    @Test
    @UseCase(id = "UC-007", scenario = "A1: No hay talleres cargados", businessRules = { "BR-004" })
    void sinTalleresMuestraLosIndicadoresEnCeroYElMensaje() {
        abrirInicio();

        afirmarIndicador("Talleres abiertos", 0);
        afirmarIndicador("Inscriptos vigentes", 0);
        afirmarIndicador("Próximos cierres", 0);
        assertThat(pagina.getByText(SIN_TALLERES)).isVisible();
        assertThat(pagina.getByRole(AriaRole.TABLE)).hasCount(0);
    }
}
