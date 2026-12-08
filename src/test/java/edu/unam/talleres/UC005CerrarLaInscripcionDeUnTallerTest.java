package edu.unam.talleres;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import edu.unam.talleres.modelo.EstadoInscripcion;
import edu.unam.talleres.modelo.Inscripcion;
import edu.unam.talleres.modelo.Taller;
import edu.unam.talleres.repositorio.InscripcionRepository;
import edu.unam.talleres.repositorio.TallerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * UC-005: cerrar la inscripción de un taller, con el reloj fijo (ADR-010).
 * El reloj marca {@link RelojFijo#HOY}; los talleres se dan de alta diez días antes
 * para que la fecha límite pueda quedar en el día de hoy o ya vencida.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(RelojFijo.class)
class UC005CerrarLaInscripcionDeUnTallerTest {

    private static final String CERRADO_OK = "La inscripción del taller quedó cerrada.";
    private static final String YA_NO_ABIERTA = "El taller ya no tiene la inscripción abierta.";
    private static final String CIERRE_EN_CONFLICTO = "El taller cambió y el cierre no quedó hecho.";

    /** Tope de intentos para que el cierre pierda la carrera al menos una vez. */
    private static final int MAXIMO_DE_INTENTOS = 300;

    @Autowired
    private MockMvc mvc;

    @Autowired
    private TallerRepository tallerRepository;

    @Autowired
    private InscripcionRepository inscripcionRepository;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void limpiar() {
        inscripcionRepository.deleteAll();
        tallerRepository.deleteAll();
    }

    private Taller tallerConFechaLimite(String nombre, LocalDate fechaLimite) {
        LocalDate alta = RelojFijo.HOY.minusDays(10);
        return tallerRepository.save(new Taller(nombre, RelojFijo.HOY.plusDays(5), fechaLimite, 5, alta));
    }

    private Taller tallerAbierto(String nombre) {
        return tallerConFechaLimite(nombre, RelojFijo.HOY.plusDays(3));
    }

    private Taller tallerCerrado(String nombre) {
        Taller taller = tallerAbierto(nombre);
        taller.cerrar(RelojFijo.HOY);
        return tallerRepository.save(taller);
    }

    private Inscripcion inscripcionVigente(Taller taller, String nombre, String documento) {
        return inscripcionRepository.save(taller.inscribir(nombre, documento, 0, false));
    }

    private String estado(Taller taller) {
        return jdbc.queryForObject("select estado from taller where id = ?", String.class, taller.getId());
    }

    private static MockHttpServletRequestBuilder cierre(Taller taller) {
        return post("/talleres/cierre").param("tallerId", taller.getId().toString());
    }

    private static MockHttpServletRequestBuilder inscripcion(Taller taller, String nombre, String documento) {
        return post("/inscripciones")
                .param("tallerId", taller.getId().toString())
                .param("nombre", nombre)
                .param("documento", documento);
    }

    private static String cuerpo(MvcResult resultado) throws Exception {
        return resultado.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private String pantalla(MockHttpServletRequestBuilder pedido, String vista) throws Exception {
        return cuerpo(mvc.perform(pedido)
                .andExpect(status().isOk())
                .andExpect(view().name(vista))
                .andReturn());
    }

    private void cerrarConExito(Taller taller) throws Exception {
        mvc.perform(cierre(taller))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/talleres/cierre"))
                .andExpect(flash().attribute("mensaje", CERRADO_OK));
    }

    @Test
    @UseCase(id = "UC-005")
    void muestraLosTalleresAbiertosCierraElElegidoYConfirma() throws Exception {
        Taller taller = tallerAbierto("Cerámica");

        assertThat(pantalla(get("/talleres/cierre"), "cierre/formulario")).contains("Cerámica");

        cerrarConExito(taller);

        assertThat(estado(taller)).isEqualTo("CERRADO");
        assertThat(pantalla(get("/talleres/cierre").flashAttr("mensaje", CERRADO_OK), "cierre/formulario"))
                .contains(CERRADO_OK)
                .doesNotContain("Cerámica");
    }

    @Test
    @UseCase(id = "UC-005", businessRules = { "BR-001" })
    void cierraSoloElTallerElegido() throws Exception {
        Taller elegido = tallerAbierto("Cerámica");
        Taller otro = tallerAbierto("Telar");

        cerrarConExito(elegido);

        assertThat(estado(elegido)).isEqualTo("CERRADO");
        assertThat(estado(otro)).isEqualTo("ABIERTO");
    }

    @Test
    @UseCase(id = "UC-005", businessRules = { "BR-002" })
    void soloOfreceLosTalleresConLaInscripcionAbierta() throws Exception {
        tallerAbierto("Taller Abierto Futuro");
        tallerConFechaLimite("Taller Abierto Hoy", RelojFijo.HOY);
        tallerConFechaLimite("Taller Vencido Ayer", RelojFijo.HOY.minusDays(1));
        tallerCerrado("Taller Ya Cerrado");

        assertThat(pantalla(get("/talleres/cierre"), "cierre/formulario"))
                .contains("Taller Abierto Futuro", "Taller Abierto Hoy")
                .doesNotContain("Taller Vencido Ayer", "Taller Ya Cerrado");
    }

    @Test
    @UseCase(id = "UC-005", businessRules = { "BR-002" })
    void cierraElMismoDiaDeLaFechaLimite() throws Exception {
        Taller taller = tallerConFechaLimite("Cerámica", RelojFijo.HOY);

        cerrarConExito(taller);

        assertThat(estado(taller)).isEqualTo("CERRADO");
    }

    @Test
    @UseCase(id = "UC-005", businessRules = { "BR-003" })
    void lasInscripcionesSiguenVigentesYSePuedenConsultarYCancelar() throws Exception {
        Taller taller = tallerAbierto("Cerámica");
        Inscripcion ana = inscripcionVigente(taller, "Ana Pérez", "30111222");
        inscripcionVigente(taller, "Luis Gómez", "30999888");

        cerrarConExito(taller);

        assertThat(inscripcionRepository.findByTallerAndEstadoOrderByIdAsc(taller, EstadoInscripcion.VIGENTE))
                .hasSize(2);
        assertThat(pantalla(get("/talleres").param("tallerId", taller.getId().toString()), "consultar/inscriptos"))
                .contains("Ana Pérez", "Luis Gómez");

        mvc.perform(post("/inscripciones/cancelar").param("inscripcionId", ana.getId().toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("mensaje", "Inscripción cancelada."));

        assertThat(inscripcionRepository.findByTallerAndEstadoOrderByIdAsc(taller, EstadoInscripcion.VIGENTE))
                .hasSize(1);
        assertThat(estado(taller)).isEqualTo("CERRADO");
    }

    @Test
    @UseCase(id = "UC-005", businessRules = { "BR-004" })
    void elTallerCerradoNoRecibeInscripcionesNiVuelveAAbrirse() throws Exception {
        Taller taller = tallerAbierto("Cerámica");

        cerrarConExito(taller);

        assertThat(pantalla(get("/inscripciones/nueva"), "inscribir/formulario")).doesNotContain("Cerámica");
        assertThat(pantalla(inscripcion(taller, "Ana Pérez", "30111222"), "inscribir/formulario"))
                .contains("La inscripción al taller ya cerró.");
        assertThat(inscripcionRepository.count()).isZero();
        assertThat(estado(taller)).isEqualTo("CERRADO");
    }

    @Test
    @UseCase(id = "UC-005", scenario = "A1: No se eligió taller", businessRules = { "BR-001" })
    void sinElegirTallerMuestraMensajeYNoCierraNinguno() throws Exception {
        Taller taller = tallerAbierto("Cerámica");

        for (MockHttpServletRequestBuilder pedido : new MockHttpServletRequestBuilder[] {
                post("/talleres/cierre"), post("/talleres/cierre").param("tallerId", "") }) {
            // Vuelve al paso 3: el mensaje se muestra junto al listado para elegir.
            assertThat(pantalla(pedido, "cierre/formulario"))
                    .contains("Hay que elegir un taller.", "Cerámica");
        }

        assertThat(estado(taller)).isEqualTo("ABIERTO");
    }

    @Test
    @UseCase(id = "UC-005", scenario = "A2: El taller ya no tiene la inscripción abierta",
            businessRules = { "BR-002" })
    void siVencioLaFechaLimiteMuestraMensajeYNoCierra() throws Exception {
        Taller taller = tallerConFechaLimite("Cerámica", RelojFijo.HOY.minusDays(1));
        inscripcionVigente(taller, "Ana Pérez", "30111222");

        assertThat(pantalla(cierre(taller), "cierre/formulario")).contains(YA_NO_ABIERTA);

        assertThat(estado(taller)).isEqualTo("ABIERTO");
        assertThat(inscripcionRepository.findByTallerAndEstadoOrderByIdAsc(taller, EstadoInscripcion.VIGENTE))
                .hasSize(1);
    }

    @Test
    @UseCase(id = "UC-005", scenario = "A2: El taller ya no tiene la inscripción abierta",
            businessRules = { "BR-002", "BR-004" })
    void siElTallerYaEstabaCerradoMuestraMensajeYSigueCerrado() throws Exception {
        Taller taller = tallerCerrado("Cerámica");

        assertThat(pantalla(cierre(taller), "cierre/formulario")).contains(YA_NO_ABIERTA);

        assertThat(estado(taller)).isEqualTo("CERRADO");
    }

    /**
     * Un cierre y una inscripción de verdad, en dos hilos y sin mocks, sobre el mismo
     * taller (ADR-003 y ADR-009). Cualquiera de las dos puede confirmar primero; se
     * repite hasta que el cierre pierda la carrera, que es el disparador de A3.
     * El cierre es más corto que la inscripción, así que se lo demora de 0 a 9 ms
     * para recorrer distintos cruces entre las dos transacciones.
     */
    @Test
    @UseCase(id = "UC-005", scenario = "A3: El taller cambió durante la confirmación")
    void siUnaInscripcionCambiaElTallerElCierreNoQuedaHecho() throws Exception {
        ExecutorService hilos = Executors.newFixedThreadPool(2);
        boolean elCierrePerdio = false;
        try {
            for (int intento = 0; intento < MAXIMO_DE_INTENTOS && !elCierrePerdio; intento++) {
                Taller taller = tallerAbierto("Cerámica " + intento);
                CyclicBarrier salida = new CyclicBarrier(2);
                long demora = intento % 10;

                Future<MvcResult> pedidoDeCierre = hilos.submit(() -> {
                    salida.await(10, TimeUnit.SECONDS);
                    Thread.sleep(demora);
                    return mvc.perform(cierre(taller)).andReturn();
                });
                Future<MvcResult> pedidoDeInscripcion = hilos.submit(() -> {
                    salida.await(10, TimeUnit.SECONDS);
                    return mvc.perform(inscripcion(taller, "Ana Pérez", "30111222")).andReturn();
                });
                MvcResult cerrado = pedidoDeCierre.get(30, TimeUnit.SECONDS);
                MvcResult inscripto = pedidoDeInscripcion.get(30, TimeUnit.SECONDS);

                boolean cierreHecho = cerrado.getResponse().getStatus() == 302;
                boolean inscripcionHecha = inscripto.getResponse().getStatus() == 302;

                assertThat(estado(taller)).isEqualTo(cierreHecho ? "CERRADO" : "ABIERTO");
                assertThat(inscripcionRepository.countByTallerAndEstado(taller, EstadoInscripcion.VIGENTE))
                        .isEqualTo(inscripcionHecha ? 1 : 0);

                if (!inscripcionHecha) {
                    // Perdió la inscripción: por conflicto, o porque leyó el taller ya cerrado.
                    assertThat(cierreHecho).isTrue();
                    assertThat(cuerpo(inscripto)).containsAnyOf(
                            "El taller cambió y la inscripción no quedó hecha.",
                            "La inscripción al taller ya cerró.");
                }
                if (!cierreHecho) {
                    assertThat(inscripcionHecha).isTrue();
                    assertThat(cerrado.getResponse().getStatus()).isEqualTo(200);
                    assertThat(cuerpo(cerrado)).contains(CIERRE_EN_CONFLICTO);
                    elCierrePerdio = true;
                }
            }
        } finally {
            hilos.shutdownNow();
        }

        assertThat(elCierrePerdio)
                .as("en %d intentos el cierre tiene que perder la carrera al menos una vez", MAXIMO_DE_INTENTOS)
                .isTrue();
    }

    @Test
    @UseCase(id = "UC-005", scenario = "A4: El bedel abandona el cierre")
    void siElBedelNoConfirmaNingunTallerQuedaCerrado() throws Exception {
        Taller taller = tallerAbierto("Cerámica");

        pantalla(get("/talleres/cierre"), "cierre/formulario");
        pantalla(get("/talleres"), "consultar/inscriptos");

        assertThat(estado(taller)).isEqualTo("ABIERTO");
    }
}
