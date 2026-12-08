package edu.unam.talleres;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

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

/**
 * UC-002 BR-005 y A6 en el navegador, con el reloj fijo (ADR-010). Los talleres se
 * dan de alta diez días antes de {@link RelojFijo#HOY} para que la fecha límite
 * pueda quedar hoy o ya vencida.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(RelojFijo.class)
class UC002FechaLimiteIT {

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

    private void abrirFormulario() {
        pagina.navigate("http://localhost:" + puerto + "/inscripciones/nueva");
    }

    @Test
    @UseCase(id = "UC-002", businessRules = { "BR-005" })
    void elListadoSoloMuestraLosTalleresConLaInscripcionAbierta() {
        tallerConFechaLimite("Taller Abierto Futuro", RelojFijo.HOY.plusDays(3));
        tallerConFechaLimite("Taller Abierto Hoy", RelojFijo.HOY);
        tallerConFechaLimite("Taller Cerrado Ayer", RelojFijo.HOY.minusDays(1));

        // Pasos 1 y 2: el sistema muestra solo los talleres con la inscripción abierta.
        abrirFormulario();

        assertThat(pagina.getByLabel("Taller")).containsText("Taller Abierto Futuro");
        assertThat(pagina.getByLabel("Taller")).containsText("Taller Abierto Hoy");
        assertThat(pagina.getByLabel("Taller")).not().containsText("Taller Cerrado Ayer");
    }

    @Test
    @UseCase(id = "UC-002", scenario = "A6: La inscripción al taller ya cerró", businessRules = { "BR-005" })
    void siLaInscripcionCerroAlConfirmarMuestraMensajeYNoInscribe() {
        Taller taller = tallerConFechaLimite("Cerámica", RelojFijo.HOY);

        // Pasos 1 a 3: el taller aún está abierto (hoy es su fecha límite) y el bedel completa los datos.
        abrirFormulario();
        pagina.getByLabel("Taller").selectOption("Cerámica");
        pagina.getByLabel("Nombre").fill("Ana Pérez");
        pagina.getByLabel("Documento").fill("30111222");

        // Antes de confirmar, la fecha límite del taller queda vencida.
        jdbc.update("UPDATE taller SET fecha_limite_inscripcion = ? WHERE id = ?",
                RelojFijo.HOY.minusDays(1), taller.getId());

        // Paso 4: el bedel confirma.
        pagina.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Inscribir")).click();

        // A6: mensaje de cierre; no se crea ninguna inscripción.
        assertThat(pagina.getByText("La inscripción al taller ya cerró.")).isVisible();
        assertThat(inscripcionRepository.count()).isZero();
    }
}
