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

import edu.unam.talleres.modelo.Taller;
import edu.unam.talleres.repositorio.InscripcionRepository;
import edu.unam.talleres.repositorio.TallerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Pruebas del caso de uso UC-001 a través del controlador MVC: el flujo
 * principal persiste el taller y cada flujo alternativo vuelve al formulario
 * con el mensaje de la regla sin crear nada.
 */
@SpringBootTest
@AutoConfigureMockMvc
class UC001DarDeAltaUnTallerTest {

    private static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("dd/MM/uuuu");

    private static final String FECHA_FUTURA = LocalDate.now().plusDays(10).format(FORMATO_FECHA);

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

    @Test
    @UseCase(id = "UC-001", businessRules = { "BR-001", "BR-003" })
    void daDeAltaElTallerAbiertoYConfirma() throws Exception {
        mvc.perform(post("/talleres")
                .param("nombre", "Cerámica")
                .param("fecha", FECHA_FUTURA)
                .param("cupo", "5"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/talleres/nuevo"))
                .andExpect(flash().attribute("mensaje", "Taller dado de alta."));

        List<Taller> talleres = talleres();
        assertThat(talleres).hasSize(1);
        Taller taller = talleres.get(0);
        assertThat(taller.getNombre()).isEqualTo("Cerámica");

        // El taller queda con su fecha y su cupo en la base.
        LocalDate fechaGuardada = jdbc.queryForObject(
                "select fecha from taller where id = ?", LocalDate.class, taller.getId());
        Integer cupoGuardado = jdbc.queryForObject(
                "select cupo from taller where id = ?", Integer.class, taller.getId());
        assertThat(fechaGuardada).isEqualTo(LocalDate.parse(FECHA_FUTURA, FORMATO_FECHA));
        assertThat(cupoGuardado).isEqualTo(5);

        // BR-003: nace abierto, sin otro estado, y puede recibir inscripciones.
        assertThat(taller.inscribir("Ana Pérez", "30111222", 0, false)).isNotNull();
    }

    @Test
    @UseCase(id = "UC-001", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-001" })
    void sinNombreMuestraMensajeYConservaLosDatos() throws Exception {
        MvcResult resultado = mvc.perform(post("/talleres")
                .param("nombre", "   ")
                .param("fecha", FECHA_FUTURA)
                .param("cupo", "5"))
                .andExpect(status().isOk())
                .andExpect(view().name("alta/formulario"))
                .andReturn();

        String html = cuerpo(resultado);
        assertThat(html).contains("El nombre es obligatorio.");
        assertThat(html).contains("value=\"" + FECHA_FUTURA + "\"");
        assertThat(html).contains("value=\"5\"");
        assertThat(talleres()).isEmpty();
    }

    @Test
    @UseCase(id = "UC-001", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-001" })
    void sinFechaMuestraMensajeYConservaLosDatos() throws Exception {
        MvcResult resultado = mvc.perform(post("/talleres")
                .param("nombre", "Cerámica")
                .param("fecha", "   ")
                .param("cupo", "5"))
                .andExpect(status().isOk())
                .andExpect(view().name("alta/formulario"))
                .andReturn();

        String html = cuerpo(resultado);
        assertThat(html).contains("La fecha se carga con formato dd/mm/aaaa.");
        assertThat(html).contains("value=\"Cerámica\"");
        assertThat(html).contains("value=\"5\"");
        assertThat(talleres()).isEmpty();
    }

    @Test
    @UseCase(id = "UC-001", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-001" })
    void conFechaDeHoyMuestraMensajeYConservaLosDatos() throws Exception {
        String hoy = LocalDate.now().format(FORMATO_FECHA);

        MvcResult resultado = mvc.perform(post("/talleres")
                .param("nombre", "Cerámica")
                .param("fecha", hoy)
                .param("cupo", "5"))
                .andExpect(status().isOk())
                .andExpect(view().name("alta/formulario"))
                .andReturn();

        String html = cuerpo(resultado);
        assertThat(html).contains("La fecha debe ser posterior a la fecha actual.");
        assertThat(html).contains("value=\"Cerámica\"");
        assertThat(html).contains("value=\"" + hoy + "\"");
        assertThat(talleres()).isEmpty();
    }

    @Test
    @UseCase(id = "UC-001", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-001" })
    void conFechaEnOtroFormatoMuestraMensajeYConservaLosDatos() throws Exception {
        MvcResult resultado = mvc.perform(post("/talleres")
                .param("nombre", "Cerámica")
                .param("fecha", LocalDate.now().plusDays(10).toString())
                .param("cupo", "5"))
                .andExpect(status().isOk())
                .andExpect(view().name("alta/formulario"))
                .andReturn();

        String html = cuerpo(resultado);
        assertThat(html).contains("La fecha se carga con formato dd/mm/aaaa.");
        assertThat(html).contains("value=\"Cerámica\"");
        assertThat(talleres()).isEmpty();
    }

    @Test
    @UseCase(id = "UC-001", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-002" })
    void conCupoNoNumericoMuestraMensajeYConservaLosDatos() throws Exception {
        MvcResult resultado = mvc.perform(post("/talleres")
                .param("nombre", "Cerámica")
                .param("fecha", FECHA_FUTURA)
                .param("cupo", "abc"))
                .andExpect(status().isOk())
                .andExpect(view().name("alta/formulario"))
                .andReturn();

        String html = cuerpo(resultado);
        assertThat(html).contains("El cupo debe ser un número entero mayor que cero y menor o igual a cien.");
        assertThat(html).contains("value=\"Cerámica\"");
        assertThat(html).contains("value=\"" + FECHA_FUTURA + "\"");
        assertThat(talleres()).isEmpty();
    }

    @Test
    @UseCase(id = "UC-001", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-002" })
    void conCupoFueraDeRangoMuestraMensajeYNoDaDeAlta() throws Exception {
        for (String cupo : List.of("0", "101", "-3")) {
            MvcResult resultado = mvc.perform(post("/talleres")
                    .param("nombre", "Cerámica")
                    .param("fecha", FECHA_FUTURA)
                    .param("cupo", cupo))
                    .andExpect(status().isOk())
                    .andExpect(view().name("alta/formulario"))
                    .andReturn();

            String html = cuerpo(resultado);
            assertThat(html).contains("El cupo debe ser un número entero mayor que cero y menor o igual a cien.");
            assertThat(html).contains("value=\"" + cupo + "\"");
            assertThat(talleres()).isEmpty();
        }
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
        assertThat(html).contains("id=\"nombre\"");
        assertThat(html).contains("id=\"fecha\"");
        assertThat(html).contains("id=\"cupo\"");
        assertThat(html).doesNotContain("alert-danger");
        assertThat(html).doesNotContain("alert-success");
        assertThat(html).contains("value=\"\"");
        assertThat(talleres()).isEmpty();
    }
}
