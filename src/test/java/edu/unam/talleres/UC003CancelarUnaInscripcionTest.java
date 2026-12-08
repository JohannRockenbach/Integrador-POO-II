package edu.unam.talleres;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import edu.unam.talleres.modelo.EstadoInscripcion;
import edu.unam.talleres.modelo.Inscripcion;
import edu.unam.talleres.modelo.Taller;
import edu.unam.talleres.repositorio.InscripcionRepository;
import edu.unam.talleres.repositorio.TallerRepository;
import edu.unam.talleres.servicio.CancelacionTransaccional;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.context.annotation.Import;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@Import(RelojFijo.class)
class UC003CancelarUnaInscripcionTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private TallerRepository tallerRepository;

    @MockitoSpyBean
    private InscripcionRepository inscripcionRepository;

    @MockitoSpyBean
    private CancelacionTransaccional cancelacionTransaccional;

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

    private List<Inscripcion> vigentes() {
        return inscripcionRepository.findByEstadoOrderByIdAsc(EstadoInscripcion.VIGENTE);
    }

    private List<Inscripcion> canceladas() {
        return inscripcionRepository.findByEstadoOrderByIdAsc(EstadoInscripcion.CANCELADA);
    }

    @Test
    @UseCase(id = "UC-003")
    void listaLasInscripcionesVigentesConTallerNombreYDocumento() throws Exception {
        Taller taller = taller("Cerámica", 5);
        inscripcion(taller, "Ana Pérez", "30111222");
        cancelada(taller, "Luis Gómez", "30333444");

        MvcResult resultado = mvc.perform(get("/inscripciones/cancelar"))
                .andExpect(status().isOk())
                .andExpect(view().name("cancelar/formulario"))
                .andReturn();

        String html = cuerpo(resultado);
        assertThat(html).contains("Cerámica");
        assertThat(html).contains("Ana Pérez");
        assertThat(html).contains("30111222");
        assertThat(html).doesNotContain("Luis Gómez");
        assertThat(html).doesNotContain("30333444");
    }

    @Test
    @UseCase(id = "UC-003", businessRules = { "BR-001", "BR-002" })
    void cancelaLaInscripcionYMuestraLaConfirmacion() throws Exception {
        Taller taller = taller("Cerámica", 5);
        Inscripcion ana = inscripcion(taller, "Ana Pérez", "30111222");

        mvc.perform(post("/inscripciones/cancelar")
                .param("inscripcionId", ana.getId().toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/inscripciones/cancelar"))
                .andExpect(flash().attribute("mensaje", "Inscripción cancelada."));

        assertThat(vigentes()).isEmpty();
        assertThat(canceladas()).extracting(Inscripcion::getId).containsExactly(ana.getId());
    }

    @Test
    @UseCase(id = "UC-003", businessRules = { "BR-002" })
    void laInscripcionCanceladaNoSeBorraYSeConservaComoConstancia() throws Exception {
        Taller taller = taller("Cerámica", 5);
        Inscripcion ana = inscripcion(taller, "Ana Pérez", "30111222");

        mvc.perform(post("/inscripciones/cancelar")
                .param("inscripcionId", ana.getId().toString()))
                .andExpect(status().is3xxRedirection());

        assertThat(inscripcionRepository.count()).isEqualTo(1);
        Inscripcion conservada = inscripcionRepository.findById(ana.getId()).orElseThrow();
        assertThat(conservada.getNombre()).isEqualTo("Ana Pérez");
        assertThat(conservada.getDocumento()).isEqualTo("30111222");
    }

    @Test
    @UseCase(id = "UC-003", businessRules = { "BR-003" })
    void alCancelarElLugarVuelveAlCupoDelTaller() throws Exception {
        Taller taller = taller("Cerámica", 1);
        Inscripcion ana = inscripcion(taller, "Ana Pérez", "30111222");

        // Con el cupo cubierto, otra persona no puede inscribirse.
        MvcResult lleno = mvc.perform(post("/inscripciones")
                .param("tallerId", taller.getId().toString())
                .param("nombre", "Luis Gómez")
                .param("documento", "30333444"))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(cuerpo(lleno)).contains("El taller ya no tiene lugar.");

        mvc.perform(post("/inscripciones/cancelar")
                .param("inscripcionId", ana.getId().toString()))
                .andExpect(status().is3xxRedirection());

        // El lugar liberado vuelve a estar disponible.
        mvc.perform(post("/inscripciones")
                .param("tallerId", taller.getId().toString())
                .param("nombre", "Luis Gómez")
                .param("documento", "30333444"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/inscripciones/nueva"));

        assertThat(inscripcionRepository.countByTallerAndEstado(taller, EstadoInscripcion.VIGENTE)).isEqualTo(1);
        assertThat(vigentes()).extracting(Inscripcion::getDocumento).containsExactly("30333444");
    }

    @Test
    @UseCase(id = "UC-003", scenario = "A1: La inscripción ya no está vigente", businessRules = { "BR-001" })
    void conInscripcionYaCanceladaMuestraMensajeYNoCambiaNada() throws Exception {
        Taller taller = taller("Cerámica", 5);
        Inscripcion luis = cancelada(taller, "Luis Gómez", "30333444");
        inscripcion(taller, "Ana Pérez", "30111222");

        MvcResult resultado = mvc.perform(post("/inscripciones/cancelar")
                .param("inscripcionId", luis.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("cancelar/formulario"))
                .andReturn();

        String html = cuerpo(resultado);
        assertThat(html).contains("La inscripción ya no está vigente.");
        assertThat(canceladas()).extracting(Inscripcion::getId).containsExactly(luis.getId());
        assertThat(vigentes()).extracting(Inscripcion::getDocumento).containsExactly("30111222");
    }

    @Test
    @UseCase(id = "UC-003", scenario = "A1: La inscripción ya no está vigente", businessRules = { "BR-001" })
    void conInscripcionInexistenteMuestraMensajeYNoCambiaNada() throws Exception {
        Taller taller = taller("Cerámica", 5);
        inscripcion(taller, "Ana Pérez", "30111222");

        MvcResult resultado = mvc.perform(post("/inscripciones/cancelar")
                .param("inscripcionId", "999999"))
                .andExpect(status().isOk())
                .andExpect(view().name("cancelar/formulario"))
                .andReturn();

        assertThat(cuerpo(resultado)).contains("La inscripción ya no está vigente.");
        assertThat(vigentes()).hasSize(1);
        assertThat(canceladas()).isEmpty();
    }

    @Test
    @UseCase(id = "UC-003", scenario = "A1: La inscripción ya no está vigente", businessRules = { "BR-001" })
    void sinInscripcionElegidaMuestraMensajeYNoCambiaNada() throws Exception {
        Taller taller = taller("Cerámica", 5);
        inscripcion(taller, "Ana Pérez", "30111222");

        MvcResult resultado = mvc.perform(post("/inscripciones/cancelar"))
                .andExpect(status().isOk())
                .andExpect(view().name("cancelar/formulario"))
                .andReturn();

        assertThat(cuerpo(resultado)).contains("La inscripción ya no está vigente.");
        assertThat(vigentes()).hasSize(1);
        assertThat(canceladas()).isEmpty();
    }

    @Test
    @UseCase(id = "UC-003", scenario = "A1: La inscripción ya no está vigente")
    void siOtroMovimientoCambioElTallerMuestraMensajeYNoCancela() throws Exception {
        Taller taller = taller("Cerámica", 5);
        Inscripcion ana = inscripcion(taller, "Ana Pérez", "30111222");
        // ADR-009: el fallo de versión sale del bean transaccional; la fachada lo traduce.
        doThrow(new ObjectOptimisticLockingFailureException(Taller.class, taller.getId()))
                .when(cancelacionTransaccional).cancelar(any());

        MvcResult resultado = mvc.perform(post("/inscripciones/cancelar")
                .param("inscripcionId", ana.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("cancelar/formulario"))
                .andReturn();

        assertThat(cuerpo(resultado)).contains("La inscripción ya no está vigente.");
        assertThat(vigentes()).extracting(Inscripcion::getId).containsExactly(ana.getId());
        assertThat(canceladas()).isEmpty();
    }

    @Test
    @UseCase(id = "UC-003", scenario = "A2: El bedel abandona la cancelación")
    void abandonarNoCambiaNingunaInscripcionYElFormularioVuelveLimpio() throws Exception {
        Taller taller = taller("Cerámica", 5);
        inscripcion(taller, "Ana Pérez", "30111222");

        // El bedel abre el formulario, no confirma y vuelve a abrirlo.
        mvc.perform(get("/inscripciones/cancelar")).andExpect(status().isOk());
        MvcResult resultado = mvc.perform(get("/inscripciones/cancelar"))
                .andExpect(status().isOk())
                .andExpect(view().name("cancelar/formulario"))
                .andReturn();

        String html = cuerpo(resultado);
        assertThat(html).contains("Ana Pérez");
        assertThat(html).doesNotContain("alert-danger");
        assertThat(html).doesNotContain("alert-success");
        assertThat(vigentes()).hasSize(1);
        assertThat(canceladas()).isEmpty();
    }
}
