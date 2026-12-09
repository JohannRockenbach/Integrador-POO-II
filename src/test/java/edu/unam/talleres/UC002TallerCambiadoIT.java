package edu.unam.talleres;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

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
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * UC-002 A4 en el navegador. El conflicto de versión es real (ADR-009): otra transacción
 * cambia el taller mientras la inscripción lo está decidiendo. El espía solo sirve para
 * ubicar ese movimiento entre la lectura del taller y la confirmación.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(RelojFijo.class)
class UC002TallerCambiadoIT {

    private static Playwright playwright;
    private static Browser browser;

    @LocalServerPort
    private int puerto;

    @Autowired
    private TallerRepository tallerRepository;

    @MockitoSpyBean
    private InscripcionRepository inscripcionRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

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
    @UseCase(id = "UC-002", scenario = "A4: El taller cambió durante la confirmación")
    void siElTallerCambioDuranteLaConfirmacionMuestraMensajeYNoInscribe() {
        Taller taller = tallerRepository.save(new Taller("Cerámica", RelojFijo.HOY.plusDays(10),
                RelojFijo.HOY.plusDays(5), 5, RelojFijo.HOY));

        var otroMovimiento = new TransactionTemplate(transactionManager);
        otroMovimiento.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        // La inscripción cuenta las vigentes después de leer el taller y antes de confirmar.
        doAnswer(invocacion -> {
            otroMovimiento.executeWithoutResult(estado -> tallerRepository.findById(taller.getId()).orElseThrow()
                    .editar("Cerámica", RelojFijo.HOY.plusDays(10), RelojFijo.HOY.plusDays(5), 4, 0));
            return 0L;
        }).when(inscripcionRepository).countByTallerAndEstado(any(), any());

        // Pasos 1 a 3: el bedel elige el taller e ingresa los datos.
        pagina.navigate("http://localhost:" + puerto + "/inscripciones/nueva");
        pagina.getByLabel("Taller").selectOption("Cerámica");
        pagina.getByLabel("Nombre").fill("Ana Pérez");
        pagina.getByLabel("Documento").fill("30111222");

        // Paso 4: el bedel confirma.
        pagina.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Inscribir")).click();

        // A4: se informa el cambio y no queda ninguna inscripción.
        assertThat(pagina.getByText("El taller cambió y la inscripción no quedó hecha.")).isVisible();
        assertThat(inscripcionRepository.count()).isZero();
        assertThat(tallerRepository.findById(taller.getId()).orElseThrow().getCupo()).isEqualTo(4);
    }
}
