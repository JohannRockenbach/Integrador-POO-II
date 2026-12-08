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
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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

/**
 * Pruebas del caso de uso UC-001 a través del controlador MVC: el flujo
 * principal persiste el taller y cada flujo alternativo vuelve al formulario
 * con el mensaje de la regla, conserva los datos ingresados y no crea nada.
 *
 * La fecha de alta sale del reloj fijo de las pruebas (ADR-010), así que las
 * fechas se expresan relativas a {@link RelojFijo#HOY}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(RelojFijo.class)
class UC001DarDeAltaUnTallerTest {

    private static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("dd/MM/uuuu");

    private static final LocalDate HOY = RelojFijo.HOY;

    private static final LocalDate INICIO = HOY.plusDays(10);

    private static final LocalDate LIMITE = HOY.plusDays(5);

    private static final String INICIO_TEXTO = enFormato(INICIO);

    private static final String LIMITE_TEXTO = enFormato(LIMITE);

    private static final String CUPO_INVALIDO =
            "El cupo debe ser un número entero mayor que cero y menor o igual a cien.";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private TallerRepository tallerRepository;

    @Autowired
    private InscripcionRepository inscripcionRepository;

    @Autowired
    private JdbcTemplate jdbc;

    private static String enFormato(LocalDate fecha) {
        return fecha.format(FORMATO_FECHA);
    }

    @BeforeEach
    void limpiar() {
        // Las inscripciones primero: la clave foránea apunta al taller.
        inscripcionRepository.deleteAll();
        tallerRepository.deleteAll();
    }

    private List<Taller> talleres() {
        return tallerRepository.findAllByOrderByIdAsc();
    }

    private String cuerpo(MvcResult resultado) throws Exception {
        return resultado.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    /** Valor que el formulario devuelve en el input indicado. */
    private String valorDeCampo(String html, String id) {
        Matcher matcher = Pattern
                .compile("id=\"" + id + "\"[^>]*value=\"([^\"]*)\"")
                .matcher(html);
        assertThat(matcher.find()).as("el formulario debe incluir el campo " + id).isTrue();
        return matcher.group(1);
    }

    private void afirmarQueConservaLosDatos(String html, String nombre, String fecha, String limite,
            String cupo) {
        assertThat(valorDeCampo(html, "nombre")).isEqualTo(nombre);
        assertThat(valorDeCampo(html, "fecha")).isEqualTo(fecha);
        assertThat(valorDeCampo(html, "fechaLimiteInscripcion")).isEqualTo(limite);
        assertThat(valorDeCampo(html, "cupo")).isEqualTo(cupo);
    }

    private MvcResult alta(String nombre, String fecha, String limite, String cupo) throws Exception {
        return mvc.perform(post("/talleres")
                .param("nombre", nombre)
                .param("fecha", fecha)
                .param("fechaLimiteInscripcion", limite)
                .param("cupo", cupo))
                .andReturn();
    }

    private void afirmarQueVuelveAlFormularioConError(MvcResult resultado, String mensaje)
            throws Exception {
        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        assertThat(resultado.getModelAndView()).isNotNull();
        assertThat(resultado.getModelAndView().getViewName()).isEqualTo("alta/formulario");

        String html = cuerpo(resultado);
        assertThat(html).contains("alert alert-danger");
        assertThat(html).contains(mensaje);
        assertThat(talleres()).isEmpty();
    }

    @Test
    @UseCase(id = "UC-001", businessRules = { "BR-001", "BR-003" })
    void daDeAltaElTallerAbiertoYConfirma() throws Exception {
        // Pasos 1 y 2: el bedel pide el alta y el sistema muestra el formulario
        // con nombre, fecha de inicio, fecha límite de inscripción y cupo.
        MvcResult formulario = mvc.perform(get("/talleres/nuevo"))
                .andExpect(status().isOk())
                .andExpect(view().name("alta/formulario"))
                .andReturn();

        String html = cuerpo(formulario);
        assertThat(html).contains("id=\"nombre\"");
        assertThat(html).contains("id=\"fecha\"");
        assertThat(html).contains("id=\"fechaLimiteInscripcion\"");
        assertThat(html).contains("id=\"cupo\"");
        // BR-001: la fecha de alta es la del sistema y no se ingresa.
        assertThat(html).doesNotContain("Fecha de alta");
        afirmarQueConservaLosDatos(html, "", "", "", "");

        // Pasos 3, 4 y 5: ingresa los datos, confirma y el sistema da de alta.
        mvc.perform(post("/talleres")
                .param("nombre", "Cerámica")
                .param("fecha", INICIO_TEXTO)
                .param("fechaLimiteInscripcion", LIMITE_TEXTO)
                .param("cupo", "5"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/talleres/nuevo"))
                .andExpect(flash().attribute("mensaje", "Taller dado de alta."));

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
        assertThat(taller.inscripcionAbierta(HOY)).isTrue();
        assertThat(taller.inscribir("Ana Pérez", "30111222", 0, false)).isNotNull();
    }

    @Test
    @UseCase(id = "UC-001", businessRules = { "BR-003" })
    void guardaElTallerConElEstadoAbierto() throws Exception {
        MvcResult resultado = alta("Cerámica", INICIO_TEXTO, LIMITE_TEXTO, "5");
        assertThat(resultado.getResponse().getStatus()).isEqualTo(302);

        // ADR-011: se lee la columna directamente, sin pasar por la entidad.
        assertThat(jdbc.queryForList("select estado from taller", String.class))
                .containsExactly("ABIERTO");
    }

    @Test
    @UseCase(id = "UC-001", businessRules = { "BR-001", "BR-002" })
    void aceptaLosLimitesDeFechaYCupo() throws Exception {
        // BR-001: se admite fecha límite igual a la fecha de inicio.
        MvcResult limiteIgualAlInicio = alta("Cerámica", enFormato(HOY.plusDays(1)), enFormato(HOY.plusDays(1)), "1");
        assertThat(limiteIgualAlInicio.getResponse().getStatus()).isEqualTo(302);

        // BR-002: uno y cien son cupos válidos.
        MvcResult cupoMaximo = alta("Dibujo", INICIO_TEXTO, LIMITE_TEXTO, "100");
        assertThat(cupoMaximo.getResponse().getStatus()).isEqualTo(302);

        assertThat(talleres()).hasSize(2);
    }

    @Test
    @UseCase(id = "UC-001", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-001" })
    void sinNombreMuestraMensajeYConservaLosDatos() throws Exception {
        MvcResult resultado = alta("   ", INICIO_TEXTO, LIMITE_TEXTO, "5");

        afirmarQueVuelveAlFormularioConError(resultado, "El nombre es obligatorio.");
        afirmarQueConservaLosDatos(cuerpo(resultado), "   ", INICIO_TEXTO, LIMITE_TEXTO, "5");
    }

    @Test
    @UseCase(id = "UC-001", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-001" })
    void sinFechaDeInicioMuestraMensajeYConservaLosDatos() throws Exception {
        MvcResult resultado = alta("Cerámica", "   ", LIMITE_TEXTO, "5");

        afirmarQueVuelveAlFormularioConError(resultado,
                "La fecha de inicio se carga con formato dd/mm/aaaa.");
        afirmarQueConservaLosDatos(cuerpo(resultado), "Cerámica", "   ", LIMITE_TEXTO, "5");
    }

    @Test
    @UseCase(id = "UC-001", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-001" })
    void sinFechaLimiteDeInscripcionMuestraMensajeYConservaLosDatos() throws Exception {
        MvcResult resultado = alta("Cerámica", INICIO_TEXTO, "   ", "5");

        afirmarQueVuelveAlFormularioConError(resultado,
                "La fecha límite de inscripción se carga con formato dd/mm/aaaa.");
        afirmarQueConservaLosDatos(cuerpo(resultado), "Cerámica", INICIO_TEXTO, "   ", "5");
    }

    @Test
    @UseCase(id = "UC-001", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-001" })
    void conFechaDeInicioNoPosteriorAlAltaMuestraMensajeYConservaLosDatos() throws Exception {
        // La fecha de alta es HOY: HOY y cualquier fecha anterior son inválidas.
        for (LocalDate fecha : List.of(HOY, HOY.minusDays(1))) {
            MvcResult resultado = alta("Cerámica", enFormato(fecha), LIMITE_TEXTO, "5");

            afirmarQueVuelveAlFormularioConError(resultado,
                    "La fecha de inicio debe ser posterior a la fecha de alta.");
            afirmarQueConservaLosDatos(cuerpo(resultado), "Cerámica", enFormato(fecha),
                    LIMITE_TEXTO, "5");
        }
    }

    @Test
    @UseCase(id = "UC-001", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-001" })
    void conFechaLimiteNoPosteriorAlAltaMuestraMensajeYConservaLosDatos() throws Exception {
        MvcResult resultado = alta("Cerámica", INICIO_TEXTO, enFormato(HOY), "5");

        afirmarQueVuelveAlFormularioConError(resultado,
                "La fecha límite de inscripción debe ser posterior a la fecha de alta.");
        afirmarQueConservaLosDatos(cuerpo(resultado), "Cerámica", INICIO_TEXTO, enFormato(HOY), "5");
    }

    @Test
    @UseCase(id = "UC-001", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-001" })
    void conFechaLimitePosteriorAlInicioMuestraMensajeYConservaLosDatos() throws Exception {
        MvcResult resultado = alta("Cerámica", enFormato(HOY.plusDays(5)), enFormato(HOY.plusDays(10)), "5");

        afirmarQueVuelveAlFormularioConError(resultado,
                "La fecha límite de inscripción no puede ser posterior a la fecha de inicio.");
        afirmarQueConservaLosDatos(cuerpo(resultado), "Cerámica", enFormato(HOY.plusDays(5)),
                enFormato(HOY.plusDays(10)), "5");
    }

    @Test
    @UseCase(id = "UC-001", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-001" })
    void conFechaEnOtroFormatoMuestraElMensajeDelCampo() throws Exception {
        // Ambas fechas se cargan con formato dd/mm/aaaa (BR-001).
        MvcResult inicioEnIso = alta("Cerámica", INICIO.toString(), LIMITE_TEXTO, "5");
        afirmarQueVuelveAlFormularioConError(inicioEnIso,
                "La fecha de inicio se carga con formato dd/mm/aaaa.");

        MvcResult limiteEnIso = alta("Cerámica", INICIO_TEXTO, LIMITE.toString(), "5");
        afirmarQueVuelveAlFormularioConError(limiteEnIso,
                "La fecha límite de inscripción se carga con formato dd/mm/aaaa.");
    }

    @Test
    @UseCase(id = "UC-001", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-002" })
    void conCupoNoNumericoMuestraMensajeYConservaLosDatos() throws Exception {
        MvcResult resultado = alta("Cerámica", INICIO_TEXTO, LIMITE_TEXTO, "abc");

        afirmarQueVuelveAlFormularioConError(resultado, CUPO_INVALIDO);
        afirmarQueConservaLosDatos(cuerpo(resultado), "Cerámica", INICIO_TEXTO, LIMITE_TEXTO, "abc");
    }

    @Test
    @UseCase(id = "UC-001", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-002" })
    void conCupoFueraDeRangoMuestraMensajeYConservaLosDatos() throws Exception {
        for (String cupo : List.of("0", "101", "-3")) {
            MvcResult resultado = alta("Cerámica", INICIO_TEXTO, LIMITE_TEXTO, cupo);

            afirmarQueVuelveAlFormularioConError(resultado, CUPO_INVALIDO);
            afirmarQueConservaLosDatos(cuerpo(resultado), "Cerámica", INICIO_TEXTO, LIMITE_TEXTO, cupo);
        }
    }

    @Test
    @UseCase(id = "UC-001", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-004" })
    void conNombreDeCientoUnCaracteresMuestraMensajeYConservaLosDatos() throws Exception {
        String nombre = "a".repeat(101);

        MvcResult resultado = alta(nombre, INICIO_TEXTO, LIMITE_TEXTO, "5");

        afirmarQueVuelveAlFormularioConError(resultado, "El nombre admite hasta 100 caracteres.");
        afirmarQueConservaLosDatos(cuerpo(resultado), nombre, INICIO_TEXTO, LIMITE_TEXTO, "5");
    }

    @Test
    @UseCase(id = "UC-001", scenario = "A2: El bedel abandona el alta")
    void abandonarDescartaLosDatosYNoDaDeAltaNada() throws Exception {
        // El bedel abre el formulario, no confirma y vuelve a abrirlo.
        mvc.perform(get("/talleres/nuevo")).andExpect(status().isOk());

        MvcResult resultado = mvc.perform(get("/talleres/nuevo"))
                .andExpect(status().isOk())
                .andExpect(view().name("alta/formulario"))
                .andReturn();

        String html = cuerpo(resultado);
        assertThat(html).doesNotContain("alert-danger");
        assertThat(html).doesNotContain("alert-success");
        afirmarQueConservaLosDatos(html, "", "", "", "");
        assertThat(talleres()).isEmpty();
    }
}
