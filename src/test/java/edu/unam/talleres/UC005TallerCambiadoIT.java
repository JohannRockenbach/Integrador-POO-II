package edu.unam.talleres;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mockingDetails;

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
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * UC-005 A3 en el navegador. El conflicto de versión es real (ADR-009): otra transacción
 * cambia el taller mientras el cierre lo está decidiendo. El espía solo sirve para
 * ubicar ese movimiento entre la lectura del taller y la confirmación.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(RelojFijo.class)
class UC005TallerCambiadoIT {

    private static Playwright playwright;
    private static Browser browser;

    @LocalServerPort
    private int puerto;

    @MockitoSpyBean
    private TallerRepository tallerRepository;

    @Autowired
    private InscripcionRepository inscripcionRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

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

    @Test
    @UseCase(id = "UC-005", scenario = "A3: El taller cambió durante la confirmación")
    void siElTallerCambioDuranteLaConfirmacionMuestraMensajeYNoCierra() {
        Taller taller = tallerRepository.save(new Taller("Cerámica", RelojFijo.HOY.plusDays(10),
                RelojFijo.HOY.plusDays(5), 5, RelojFijo.HOY));

        var otroMovimiento = new TransactionTemplate(transactionManager);
        otroMovimiento.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        // El cierre lee el taller con findById y confirma después. El espía de un repositorio
        // delega en el bean real: por eso la lectura se pide a su respuesta por defecto.
        var lecturaReal = mockingDetails(tallerRepository).getMockCreationSettings().getDefaultAnswer();
        doAnswer(invocacion -> {
            Object leido = lecturaReal.answer(invocacion);
            otroMovimiento.executeWithoutResult(estado -> tallerRepository.getReferenceById(taller.getId())
                    .editar("Cerámica", RelojFijo.HOY.plusDays(10), RelojFijo.HOY.plusDays(5), 4, 0));
            return leido;
        }).when(tallerRepository).findById(taller.getId());

        // Pasos 1 a 3: el bedel elige el taller.
        pagina.navigate("http://localhost:" + puerto + "/talleres/cierre");
        pagina.getByLabel("Taller").selectOption("Cerámica");

        // Paso 4: el bedel confirma.
        pagina.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Cerrar la inscripción")).click();

        // A3: se informa el cambio y el cierre no quedó hecho; el otro movimiento sí.
        assertThat(pagina.getByText("El taller cambió y el cierre no quedó hecho.")).isVisible();
        assertThat(jdbc.queryForObject("select estado from taller where id = ?", String.class, taller.getId()))
                .isEqualTo("ABIERTO");
        assertThat(jdbc.queryForObject("select cupo from taller where id = ?", Integer.class, taller.getId()))
                .isEqualTo(4);
    }
}
