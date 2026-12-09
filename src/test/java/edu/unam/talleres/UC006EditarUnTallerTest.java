package edu.unam.talleres;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import edu.unam.talleres.modelo.EstadoInscripcion;
import edu.unam.talleres.modelo.EstadoTaller;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Pruebas de UC-006 a través del controlador MVC. El flujo principal corrige el
 * taller y conserva sus inscripciones y su estado; cada flujo alternativo vuelve
 * al formulario con el mensaje de la regla y no guarda una edición inválida.
 *
 * La fecha de alta de los talleres sale de {@link RelojFijo#HOY} para que las
 * fechas no dependan del día en que corren las pruebas (ADR-010).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(RelojFijo.class)
class UC006EditarUnTallerTest {

    private static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("dd/MM/uuuu");

    private static final LocalDate HOY = RelojFijo.HOY;

    private static final LocalDate ALTA = HOY.minusDays(10);

    private static final String EDITADO_OK = "Taller editado.";

    private static final String NO_ENCONTRADO = "No se encontró el taller.";

    private static final String CUPO_BAJO = "El cupo no puede ser menor que la cantidad de inscripciones vigentes.";

    private static final String TALLER_CAMBIO = "El taller cambió y la edición no quedó hecha.";

    private static final String CUPO_INVALIDO =
            "El cupo debe ser un número entero mayor que cero y menor o igual a cien.";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private TallerRepository tallerRepository;

    @Autowired
    private InscripcionRepository inscripcionRepository;

    @BeforeEach
    void limpiar() {
        inscripcionRepository.deleteAll();
        tallerRepository.deleteAll();
    }

    private static String enFormato(LocalDate fecha) {
        return fecha.format(FORMATO_FECHA);
    }

    private Taller taller(String nombre, LocalDate fecha, LocalDate fechaLimite, int cupo) {
        return tallerRepository.save(new Taller(nombre, fecha, fechaLimite, cupo, ALTA));
    }

    private Taller tallerAbierto(String nombre) {
        return taller(nombre, HOY.plusDays(10), HOY.plusDays(5), 5);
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

    private long versionDe(Taller taller) {
        return recargar(taller).getVersion();
    }

    private static String cuerpo(MvcResult resultado) throws Exception {
        return resultado.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    /** Valor que el formulario devuelve en el input indicado. */
    private static String valorDeCampo(String html, String id) {
        Matcher matcher = Pattern.compile("id=\"" + id + "\"[^>]*value=\"([^\"]*)\"").matcher(html);
        assertThat(matcher.find()).as("el formulario debe incluir el campo " + id).isTrue();
        return matcher.group(1);
    }

    private static void afirmarQueConservaLosDatos(String html, String nombre, String fecha,
            String limite, String cupo) {
        assertThat(valorDeCampo(html, "nombre")).isEqualTo(nombre);
        assertThat(valorDeCampo(html, "fecha")).isEqualTo(fecha);
        assertThat(valorDeCampo(html, "fechaLimiteInscripcion")).isEqualTo(limite);
        assertThat(valorDeCampo(html, "cupo")).isEqualTo(cupo);
    }

    private void afirmarQueConservaLaEdicionAnterior(Taller taller, String nombre, LocalDate fecha,
            LocalDate limite, int cupo, EstadoTaller estado) {
        Taller actual = recargar(taller);
        assertThat(actual.getNombre()).isEqualTo(nombre);
        assertThat(actual.getFecha()).isEqualTo(fecha);
        assertThat(actual.getFechaLimiteInscripcion()).isEqualTo(limite);
        assertThat(actual.getCupo()).isEqualTo(cupo);
        assertThat(actual.getFechaAlta()).isEqualTo(taller.getFechaAlta());
        assertThat(actual.getEstado()).isEqualTo(estado);
    }

    private MvcResult pantalla(MockHttpServletRequestBuilder pedido, String vista) throws Exception {
        return mvc.perform(pedido)
                .andExpect(status().isOk())
                .andExpect(view().name(vista))
                .andReturn();
    }

    private static MockHttpServletRequestBuilder edicion(Taller taller, long version, String nombre,
            String fecha, String limite, String cupo) {
        return post("/talleres/edicion")
                .param("tallerId", taller.getId().toString())
                .param("version", Long.toString(version))
                .param("nombre", nombre)
                .param("fecha", fecha)
                .param("fechaLimiteInscripcion", limite)
                .param("cupo", cupo);
    }

    private void editarConExito(Taller taller, String nombre, LocalDate fecha, LocalDate limite,
            int cupo) throws Exception {
        mvc.perform(edicion(taller, versionDe(taller), nombre, enFormato(fecha), enFormato(limite),
                Integer.toString(cupo)))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/talleres/edicion?tallerId=" + taller.getId()))
                .andExpect(flash().attribute("mensaje", EDITADO_OK));
    }

    @Test
    @UseCase(id = "UC-006", businessRules = { "BR-001", "BR-004" })
    void muestraLosTalleresEditaElElegidoYConservaInscripcionesYEstado() throws Exception {
        Taller taller = tallerAbierto("Cerámica");
        tallerCerrado("Telar");
        inscribir(taller, "Ana Pérez", "30111222");
        cancelar(taller, "Luis Gómez", "30333444");

        // Paso 2: se listan todos los talleres, abiertos y cerrados, con nombre y estado.
        assertThat(cuerpo(pantalla(get("/talleres/edicion"), "editar/formulario")))
                .contains("Cerámica (Abierto)", "Telar (Cerrado)");

        // Paso 4: el formulario muestra los datos actuales del taller.
        String formulario = cuerpo(pantalla(
                get("/talleres/edicion").param("tallerId", taller.getId().toString()),
                "editar/formulario"));
        afirmarQueConservaLosDatos(formulario, "Cerámica", enFormato(HOY.plusDays(10)),
                enFormato(HOY.plusDays(5)), "5");

        // Pasos 5 a 7: corrige, confirma y el sistema guarda y muestra la confirmación.
        LocalDate nuevoInicio = HOY.plusDays(20);
        LocalDate nuevoLimite = HOY.plusDays(8);
        editarConExito(taller, "Cerámica y Mosaico", nuevoInicio, nuevoLimite, 6);

        afirmarQueConservaLaEdicionAnterior(taller, "Cerámica y Mosaico", nuevoInicio, nuevoLimite,
                6, EstadoTaller.ABIERTO);
        assertThat(cuerpo(pantalla(
                get("/talleres/edicion").param("tallerId", taller.getId().toString())
                        .flashAttr("mensaje", EDITADO_OK),
                "editar/formulario")))
                .contains(EDITADO_OK, "Cerámica y Mosaico");

        // BR-004: las inscripciones vigentes siguen vigentes y las canceladas siguen canceladas.
        assertThat(inscripcionRepository.findByTallerAndEstadoOrderByIdAsc(taller,
                EstadoInscripcion.VIGENTE)).extracting(Inscripcion::getDocumento)
                .containsExactly("30111222");
        assertThat(inscripcionRepository.findByTallerAndEstadoOrderByIdAsc(taller,
                EstadoInscripcion.CANCELADA)).extracting(Inscripcion::getDocumento)
                .containsExactly("30333444");
    }

    @Test
    @UseCase(id = "UC-006", businessRules = { "BR-001" })
    void editaUnTallerCerradoConFechaLimiteVencidaSinCambiarSuEstadoNiSuFechaDeAlta() throws Exception {
        Taller taller = tallerCerrado("Cerámica");
        LocalDate fechaAlta = taller.getFechaAlta();
        LocalDate nuevoLimite = HOY.minusDays(1);

        editarConExito(taller, "Cerámica corregida", HOY.plusDays(10), nuevoLimite, 4);

        Taller actual = recargar(taller);
        assertThat(actual.getNombre()).isEqualTo("Cerámica corregida");
        assertThat(actual.getFechaLimiteInscripcion()).isEqualTo(nuevoLimite);
        assertThat(actual.getFechaAlta()).isEqualTo(fechaAlta);
        // BR-001 y BR-004: la edición no reabre un taller cerrado.
        assertThat(actual.getEstado()).isEqualTo(EstadoTaller.CERRADO);
    }

    @Test
    @UseCase(id = "UC-006", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-002" })
    void conNombreFaltanteODemasiadoLargoMuestraElMensajeYNoGuarda() throws Exception {
        Taller taller = tallerAbierto("Cerámica");
        long version = versionDe(taller);
        String largo = "N".repeat(101);

        String[][] casos = {
                { "", "El nombre es obligatorio." },
                { largo, "El nombre admite hasta 100 caracteres." }
        };
        for (String[] caso : casos) {
            MvcResult resultado = pantalla(edicion(taller, version, caso[0], enFormato(HOY.plusDays(20)),
                    enFormato(HOY.plusDays(8)), "6"), "editar/formulario");

            assertThat(cuerpo(resultado)).contains(caso[1]);
            afirmarQueConservaLosDatos(cuerpo(resultado), caso[0], enFormato(HOY.plusDays(20)),
                    enFormato(HOY.plusDays(8)), "6");
        }

        afirmarQueConservaLaEdicionAnterior(taller, "Cerámica", HOY.plusDays(10), HOY.plusDays(5), 5,
                EstadoTaller.ABIERTO);
    }

    @Test
    @UseCase(id = "UC-006", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-002" })
    void conFechasQueNoCumplenLasReglasDelAltaMuestraElMensajeYNoGuarda() throws Exception {
        Taller taller = tallerAbierto("Cerámica");
        long version = versionDe(taller);

        String[][] casos = {
                // fecha de inicio anterior o igual a la fecha de alta
                { enFormato(ALTA), enFormato(HOY.plusDays(5)),
                        "La fecha de inicio debe ser posterior a la fecha de alta." },
                // fecha límite anterior o igual a la fecha de alta
                { enFormato(HOY.plusDays(10)), enFormato(ALTA),
                        "La fecha límite de inscripción debe ser posterior a la fecha de alta." },
                // fecha límite posterior a la fecha de inicio
                { enFormato(HOY.plusDays(5)), enFormato(HOY.plusDays(10)),
                        "La fecha límite de inscripción no puede ser posterior a la fecha de inicio." }
        };
        for (String[] caso : casos) {
            MvcResult resultado = pantalla(edicion(taller, version, "Cerámica corregida", caso[0],
                    caso[1], "6"), "editar/formulario");

            assertThat(cuerpo(resultado)).contains(caso[2]);
            afirmarQueConservaLosDatos(cuerpo(resultado), "Cerámica corregida", caso[0], caso[1], "6");
        }

        afirmarQueConservaLaEdicionAnterior(taller, "Cerámica", HOY.plusDays(10), HOY.plusDays(5), 5,
                EstadoTaller.ABIERTO);
    }

    @Test
    @UseCase(id = "UC-006", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-002" })
    void conCupoOMesInvalidoMuestraElMensajeYNoGuarda() throws Exception {
        Taller taller = tallerAbierto("Cerámica");
        long version = versionDe(taller);

        String[][] casos = {
                { "0", CUPO_INVALIDO },
                { "101", CUPO_INVALIDO },
                { "abc", CUPO_INVALIDO }
        };
        for (String[] caso : casos) {
            MvcResult resultado = pantalla(edicion(taller, version, "Cerámica", enFormato(HOY.plusDays(10)),
                    enFormato(HOY.plusDays(5)), caso[0]), "editar/formulario");

            assertThat(cuerpo(resultado)).contains(caso[1]);
            afirmarQueConservaLosDatos(cuerpo(resultado), "Cerámica", enFormato(HOY.plusDays(10)),
                    enFormato(HOY.plusDays(5)), caso[0]);
        }

        // Una fecha con formato inválido también vuelve al formulario con su mensaje.
        MvcResult fechaMalEscrita = pantalla(edicion(taller, version, "Cerámica", "31/02/2026",
                enFormato(HOY.plusDays(5)), "6"), "editar/formulario");
        assertThat(cuerpo(fechaMalEscrita)).contains("La fecha de inicio se carga con formato dd/mm/aaaa.");
        afirmarQueConservaLosDatos(cuerpo(fechaMalEscrita), "Cerámica", "31/02/2026",
                enFormato(HOY.plusDays(5)), "6");

        afirmarQueConservaLaEdicionAnterior(taller, "Cerámica", HOY.plusDays(10), HOY.plusDays(5), 5,
                EstadoTaller.ABIERTO);
    }

    @Test
    @UseCase(id = "UC-006", scenario = "A2: El cupo queda por debajo de las inscripciones vigentes",
            businessRules = { "BR-003" })
    void siElCupoQuedaPorDebajoDeLasInscripcionesVigentesMuestraElMensajeYNoGuarda() throws Exception {
        Taller taller = taller("Cerámica", HOY.plusDays(10), HOY.plusDays(5), 5);
        inscribir(taller, "Ana Pérez", "30111222");
        inscribir(taller, "Luis Gómez", "30333444");

        MvcResult resultado = pantalla(edicion(taller, versionDe(taller), "Cerámica corregida",
                enFormato(HOY.plusDays(20)), enFormato(HOY.plusDays(8)), "1"), "editar/formulario");

        assertThat(cuerpo(resultado)).contains(CUPO_BAJO);
        afirmarQueConservaLosDatos(cuerpo(resultado), "Cerámica corregida", enFormato(HOY.plusDays(20)),
                enFormato(HOY.plusDays(8)), "1");
        afirmarQueConservaLaEdicionAnterior(taller, "Cerámica", HOY.plusDays(10), HOY.plusDays(5), 5,
                EstadoTaller.ABIERTO);
        assertThat(inscripcionRepository.countByTallerAndEstado(taller, EstadoInscripcion.VIGENTE))
                .isEqualTo(2);
    }

    @Test
    @UseCase(id = "UC-006", businessRules = { "BR-003" })
    void lasInscripcionesCanceladasNoCuentanParaElCupo() throws Exception {
        Taller taller = taller("Cerámica", HOY.plusDays(10), HOY.plusDays(5), 5);
        inscribir(taller, "Ana Pérez", "30111222");
        cancelar(taller, "Luis Gómez", "30333444");

        // Hay una sola inscripción vigente: un cupo de 1 alcanza.
        editarConExito(taller, "Cerámica", HOY.plusDays(10), HOY.plusDays(5), 1);

        assertThat(recargar(taller).getCupo()).isEqualTo(1);
    }

    @Test
    @UseCase(id = "UC-006", scenario = "A3: El taller cambió durante la edición")
    void siElTallerCambioDesdeQueSeAbrioElFormularioNoGuardaLaEdicion() throws Exception {
        Taller taller = tallerAbierto("Cerámica");
        long versionDelFormulario = versionDe(taller);

        // Otro movimiento cambia el taller después de que el bedel abrió el formulario.
        Taller otro = recargar(taller);
        otro.editar("Cerámica ya corregida", HOY.plusDays(12), HOY.plusDays(6), 4, 0);
        tallerRepository.save(otro);
        long versionVigente = versionDe(taller);
        assertThat(versionVigente).isNotEqualTo(versionDelFormulario);

        MvcResult resultado = pantalla(edicion(taller, versionDelFormulario, "Cerámica desde el formulario",
                enFormato(HOY.plusDays(20)), enFormato(HOY.plusDays(8)), "6"), "editar/formulario");

        assertThat(cuerpo(resultado)).contains(TALLER_CAMBIO);
        // A3 termina el caso: no se guarda la edición y queda lo que ya estaba.
        afirmarQueConservaLaEdicionAnterior(taller, "Cerámica ya corregida", HOY.plusDays(12),
                HOY.plusDays(6), 4, EstadoTaller.ABIERTO);
        assertThat(recargar(taller).getVersion()).isEqualTo(versionVigente);
    }

    @Test
    @UseCase(id = "UC-006", scenario = "A4: El taller elegido no existe")
    void siElTallerNoExisteMuestraElMensajeYNoCambiaNada() throws Exception {
        Taller taller = tallerAbierto("Cerámica");

        MvcResult resultado = pantalla(get("/talleres/edicion").param("tallerId", "999999"),
                "editar/formulario");

        assertThat(cuerpo(resultado)).contains(NO_ENCONTRADO, "Cerámica (Abierto)");
        afirmarQueConservaLaEdicionAnterior(taller, "Cerámica", HOY.plusDays(10), HOY.plusDays(5), 5,
                EstadoTaller.ABIERTO);
    }

    @Test
    @UseCase(id = "UC-006", scenario = "A5: El bedel abandona la edición")
    void siElBedelAbandonaLaEdicionNoSeGuardaNingunCambio() throws Exception {
        Taller taller = tallerAbierto("Cerámica");

        // El bedel abre el formulario y se va sin confirmar.
        pantalla(get("/talleres/edicion"), "editar/formulario");
        pantalla(get("/talleres/edicion").param("tallerId", taller.getId().toString()),
                "editar/formulario");

        afirmarQueConservaLaEdicionAnterior(taller, "Cerámica", HOY.plusDays(10), HOY.plusDays(5), 5,
                EstadoTaller.ABIERTO);
        assertThat(inscripcionRepository.count()).isZero();
    }

    @Test
    @UseCase(id = "UC-006", businessRules = { "BR-004", "BR-005" })
    void laFechaLimitePuedeQuedarEnElPasadoYElTallerSigueAbiertoSinAdmitirInscripciones() throws Exception {
        Taller taller = tallerAbierto("Cerámica");
        LocalDate nuevoLimite = HOY.minusDays(1);

        editarConExito(taller, "Cerámica", HOY.plusDays(10), nuevoLimite, 5);

        Taller actual = recargar(taller);
        assertThat(actual.getFechaLimiteInscripcion()).isEqualTo(nuevoLimite);
        assertThat(actual.getEstado()).isEqualTo(EstadoTaller.ABIERTO);

        // Ya no admite inscripciones: el taller sigue abierto pero la fecha límite pasó.
        assertThat(cuerpo(pantalla(get("/inscripciones/nueva"), "inscribir/formulario")))
                .doesNotContain("Cerámica");
        mvc.perform(post("/inscripciones")
                .param("tallerId", taller.getId().toString())
                .param("nombre", "Ana Pérez")
                .param("documento", "30111222"))
                .andExpect(status().isOk())
                .andExpect(view().name("inscribir/formulario"))
                .andExpect(content().string(containsString("La inscripción al taller ya cerró.")));
        assertThat(inscripcionRepository.count()).isZero();
    }
}
