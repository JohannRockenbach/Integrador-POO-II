package edu.unam.talleres;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import edu.unam.talleres.modelo.EstadoInscripcion;
import edu.unam.talleres.modelo.Inscripcion;
import edu.unam.talleres.modelo.Taller;
import edu.unam.talleres.repositorio.InscripcionRepository;
import edu.unam.talleres.repositorio.TallerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.context.annotation.Import;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@Import(RelojFijo.class)
class UC004ConsultarInscriptosTest {

    private static final String SIN_INSCRIPTOS = "El taller no tiene inscriptos vigentes.";

    private static final String TALLER_NO_ENCONTRADO = "No se encontró el taller.";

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

    private Taller taller(String nombre, int cupo) {
        return tallerRepository.save(new Taller(nombre, RelojFijo.HOY.plusDays(10), RelojFijo.HOY.plusDays(5), cupo, RelojFijo.HOY));
    }

    private Inscripcion inscripcion(Taller taller, String nombre, String documento) {
        return inscripcionRepository.save(new Inscripcion(taller, nombre, documento));
    }

    private Inscripcion cancelada(Taller taller, String nombre, String documento) {
        Inscripcion inscripcion = new Inscripcion(taller, nombre, documento);
        inscripcion.cancelar();
        return inscripcionRepository.save(inscripcion);
    }

    private String cuerpo(MvcResult resultado) throws Exception {
        return resultado.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    @UseCase(id = "UC-004", businessRules = { "BR-001", "BR-002" })
    void alElegirUnTallerMuestraLosInscriptosVigentesConNombreYDocumento() throws Exception {
        Taller ceramica = taller("Cerámica", 5);
        Taller pintura = taller("Pintura", 5);
        inscripcion(ceramica, "Ana Pérez", "30111222");
        inscripcion(ceramica, "Luis Gómez", "30333444");
        inscripcion(pintura, "Marta Díaz", "30555666");

        // Pasos 1 y 2: el bedel solicita la consulta y el sistema muestra los talleres.
        MvcResult listado = mvc.perform(get("/talleres"))
                .andExpect(status().isOk())
                .andExpect(view().name("consultar/inscriptos"))
                .andReturn();
        String htmlListado = cuerpo(listado);
        assertThat(htmlListado).contains("Cerámica").contains("Pintura");
        assertThat(htmlListado).doesNotContain("Ana Pérez");
        assertThat(htmlListado).doesNotContain(SIN_INSCRIPTOS);

        // Pasos 3 y 4: el bedel elige el taller y el sistema muestra sus inscriptos vigentes.
        MvcResult resultado = mvc.perform(get("/talleres").param("tallerId", ceramica.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("consultar/inscriptos"))
                .andReturn();

        String html = cuerpo(resultado);
        assertThat(html).contains("Inscriptos de Cerámica");
        assertThat(html).contains("Ana Pérez").contains("30111222");
        assertThat(html).contains("Luis Gómez").contains("30333444");
        assertThat(html).doesNotContain("Marta Díaz").doesNotContain("30555666");
        assertThat(html).doesNotContain(SIN_INSCRIPTOS);
    }

    @Test
    @UseCase(id = "UC-004", businessRules = { "BR-001" })
    void noMuestraLasInscripcionesCanceladas() throws Exception {
        Taller taller = taller("Cerámica", 5);
        inscripcion(taller, "Ana Pérez", "30111222");
        cancelada(taller, "Luis Gómez", "30333444");

        MvcResult resultado = mvc.perform(get("/talleres").param("tallerId", taller.getId().toString()))
                .andExpect(status().isOk())
                .andReturn();

        String html = cuerpo(resultado);
        assertThat(html).contains("Ana Pérez").contains("30111222");
        assertThat(html).doesNotContain("Luis Gómez").doesNotContain("30333444");
    }

    @Test
    @UseCase(id = "UC-004", scenario = "A1: Taller sin inscriptos vigentes", businessRules = { "BR-001" })
    void tallerSinInscripcionesMuestraElMensajeDeSinInscriptos() throws Exception {
        Taller taller = taller("Cerámica", 5);

        MvcResult resultado = mvc.perform(get("/talleres").param("tallerId", taller.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("consultar/inscriptos"))
                .andReturn();

        String html = cuerpo(resultado);
        assertThat(html).contains("Inscriptos de Cerámica");
        assertThat(html).contains(SIN_INSCRIPTOS);
        assertThat(html).doesNotContain("<table");
    }

    @Test
    @UseCase(id = "UC-004", scenario = "A1: Taller sin inscriptos vigentes", businessRules = { "BR-001" })
    void tallerSoloConInscripcionesCanceladasMuestraElMensajeDeSinInscriptos() throws Exception {
        Taller taller = taller("Cerámica", 5);
        cancelada(taller, "Luis Gómez", "30333444");

        MvcResult resultado = mvc.perform(get("/talleres").param("tallerId", taller.getId().toString()))
                .andExpect(status().isOk())
                .andReturn();

        String html = cuerpo(resultado);
        assertThat(html).contains(SIN_INSCRIPTOS);
        assertThat(html).doesNotContain("Luis Gómez").doesNotContain("30333444");
    }

    @Test
    @UseCase(id = "UC-004", scenario = "A2: El bedel abandona la consulta")
    void abandonarNoMuestraResultadosNiCambiaNingunDato() throws Exception {
        Taller taller = taller("Cerámica", 5);
        inscripcion(taller, "Ana Pérez", "30111222");
        cancelada(taller, "Luis Gómez", "30333444");

        // El bedel abre la consulta, no elige ningún taller y vuelve a abrirla.
        mvc.perform(get("/talleres")).andExpect(status().isOk());
        MvcResult resultado = mvc.perform(get("/talleres"))
                .andExpect(status().isOk())
                .andExpect(view().name("consultar/inscriptos"))
                .andReturn();

        String html = cuerpo(resultado);
        assertThat(html).doesNotContain("Inscriptos de");
        assertThat(html).doesNotContain("Ana Pérez");
        assertThat(html).doesNotContain(SIN_INSCRIPTOS);
        assertThat(tallerRepository.count()).isEqualTo(1);
        assertThat(inscripcionRepository.findByEstadoOrderByIdAsc(EstadoInscripcion.VIGENTE)).hasSize(1);
        assertThat(inscripcionRepository.findByEstadoOrderByIdAsc(EstadoInscripcion.CANCELADA)).hasSize(1);
    }

    @Test
    @UseCase(id = "UC-004", scenario = "A3: El taller no existe")
    void unTallerInexistenteMuestraElMensajeDeTallerNoEncontrado() throws Exception {
        Taller taller = taller("Cerámica", 5);
        inscripcion(taller, "Ana Pérez", "30111222");

        // ADR-006: no hay redirección; se vuelve a mostrar la consulta con el mensaje.
        MvcResult resultado = mvc.perform(get("/talleres").param("tallerId", "999999"))
                .andExpect(status().isOk())
                .andExpect(view().name("consultar/inscriptos"))
                .andReturn();

        String html = cuerpo(resultado);
        assertThat(html).contains(TALLER_NO_ENCONTRADO);
        assertThat(html).contains("Cerámica");
        assertThat(html).doesNotContain("Inscriptos de");
        assertThat(html).doesNotContain("Ana Pérez").doesNotContain("30111222");
        assertThat(html).doesNotContain(SIN_INSCRIPTOS);
        assertThat(tallerRepository.count()).isEqualTo(1);
        assertThat(inscripcionRepository.count()).isEqualTo(1);
    }
}
