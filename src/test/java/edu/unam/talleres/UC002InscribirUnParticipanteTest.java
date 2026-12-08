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
import edu.unam.talleres.servicio.InscripcionTransaccional;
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
class UC002InscribirUnParticipanteTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private TallerRepository tallerRepository;

    @MockitoSpyBean
    private InscripcionRepository inscripcionRepository;

    @MockitoSpyBean
    private InscripcionTransaccional inscripcionTransaccional;

    @BeforeEach
    void limpiar() {
        inscripcionRepository.deleteAll();
        tallerRepository.deleteAll();
    }

    private Taller taller(String nombre, int cupo) {
        return tallerRepository.save(new Taller(nombre, RelojFijo.HOY.plusDays(10), RelojFijo.HOY.plusDays(5), cupo, RelojFijo.HOY));
    }

    private String cuerpo(MvcResult resultado) throws Exception {
        return resultado.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private List<Inscripcion> vigentes(Taller taller) {
        return inscripcionRepository.findByTallerAndEstadoOrderByIdAsc(taller, EstadoInscripcion.VIGENTE);
    }

    @Test
    @UseCase(id = "UC-002", businessRules = { "BR-001", "BR-004" })
    void inscribeAlParticipanteComoVigente() throws Exception {
        Taller taller = taller("Cerámica", 5);

        mvc.perform(post("/inscripciones")
                .param("tallerId", taller.getId().toString())
                .param("nombre", "Ana Pérez")
                .param("documento", "30111222"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/inscripciones/nueva"))
                .andExpect(flash().attribute("mensaje", "Participante inscripto."));

        List<Inscripcion> inscripciones = vigentes(taller);
        assertThat(inscripciones).hasSize(1);
        assertThat(inscripciones.get(0).getNombre()).isEqualTo("Ana Pérez");
        assertThat(inscripciones.get(0).getDocumento()).isEqualTo("30111222");
    }

    @Test
    @UseCase(id = "UC-002", businessRules = { "BR-002" })
    void alInscribirElTallerTieneUnLugarMenos() throws Exception {
        Taller taller = taller("Cerámica", 2);

        mvc.perform(post("/inscripciones")
                .param("tallerId", taller.getId().toString())
                .param("nombre", "Ana Pérez")
                .param("documento", "30111222"))
                .andExpect(status().is3xxRedirection());
        mvc.perform(post("/inscripciones")
                .param("tallerId", taller.getId().toString())
                .param("nombre", "Luis Gómez")
                .param("documento", "30333444"))
                .andExpect(status().is3xxRedirection());

        // Con el cupo cubierto, la siguiente inscripción ya no entra.
        mvc.perform(post("/inscripciones")
                .param("tallerId", taller.getId().toString())
                .param("nombre", "Eva Ruiz")
                .param("documento", "30555666"))
                .andExpect(status().isOk());

        assertThat(vigentes(taller)).hasSize(2);
    }

    @Test
    @UseCase(id = "UC-002", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-001" })
    void sinNombreMuestraMensajeYConservaLosDatos() throws Exception {
        Taller taller = taller("Cerámica", 5);

        MvcResult resultado = mvc.perform(post("/inscripciones")
                .param("tallerId", taller.getId().toString())
                .param("nombre", "")
                .param("documento", "30111222"))
                .andExpect(status().isOk())
                .andExpect(view().name("inscribir/formulario"))
                .andReturn();

        String html = cuerpo(resultado);
        assertThat(html).contains("El nombre es obligatorio.");
        assertThat(html).contains("value=\"30111222\"");
        assertThat(inscripcionRepository.count()).isZero();
    }

    @Test
    @UseCase(id = "UC-002", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-001" })
    void sinDocumentoMuestraMensajeYConservaLosDatos() throws Exception {
        Taller taller = taller("Cerámica", 5);

        MvcResult resultado = mvc.perform(post("/inscripciones")
                .param("tallerId", taller.getId().toString())
                .param("nombre", "Ana Pérez")
                .param("documento", "   "))
                .andExpect(status().isOk())
                .andExpect(view().name("inscribir/formulario"))
                .andReturn();

        String html = cuerpo(resultado);
        assertThat(html).contains("El documento es obligatorio.");
        assertThat(html).contains("value=\"Ana Pérez\"");
        assertThat(inscripcionRepository.count()).isZero();
    }

    @Test
    @UseCase(id = "UC-002", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-001" })
    void sinTallerMuestraMensajeYConservaLosDatos() throws Exception {
        taller("Cerámica", 5);

        MvcResult resultado = mvc.perform(post("/inscripciones")
                .param("nombre", "Ana Pérez")
                .param("documento", "30111222"))
                .andExpect(status().isOk())
                .andExpect(view().name("inscribir/formulario"))
                .andReturn();

        String html = cuerpo(resultado);
        assertThat(html).contains("El taller es obligatorio.");
        assertThat(html).contains("value=\"Ana Pérez\"");
        assertThat(html).contains("value=\"30111222\"");
        assertThat(inscripcionRepository.count()).isZero();
    }

    @Test
    @UseCase(id = "UC-002", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-006" })
    void conDocumentoDemasiadoLargoMuestraMensajeYConservaLosDatos() throws Exception {
        Taller taller = taller("Cerámica", 5);

        MvcResult resultado = mvc.perform(post("/inscripciones")
                .param("tallerId", taller.getId().toString())
                .param("nombre", "Ana Pérez")
                .param("documento", "30.123.456"))
                .andExpect(status().isOk())
                .andExpect(view().name("inscribir/formulario"))
                .andReturn();

        String html = cuerpo(resultado);
        assertThat(html).contains("El documento admite hasta 9 caracteres.");
        assertThat(html).contains("value=\"" + taller.getId() + "\" selected");
        assertThat(html).contains("value=\"Ana Pérez\"");
        assertThat(html).contains("value=\"30.123.456\"");
        assertThat(inscripcionRepository.count()).isZero();
    }

    @Test
    @UseCase(id = "UC-002", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-006" })
    void conNombreDemasiadoLargoMuestraMensajeYConservaLosDatos() throws Exception {
        Taller taller = taller("Cerámica", 5);
        String nombre = "a".repeat(101);

        MvcResult resultado = mvc.perform(post("/inscripciones")
                .param("tallerId", taller.getId().toString())
                .param("nombre", nombre)
                .param("documento", "30111222"))
                .andExpect(status().isOk())
                .andExpect(view().name("inscribir/formulario"))
                .andReturn();

        String html = cuerpo(resultado);
        assertThat(html).contains("El nombre admite hasta 100 caracteres.");
        assertThat(html).contains("value=\"" + taller.getId() + "\" selected");
        assertThat(html).contains("value=\"" + nombre + "\"");
        assertThat(html).contains("value=\"30111222\"");
        assertThat(inscripcionRepository.count()).isZero();
    }

    @Test
    @UseCase(id = "UC-002", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-007" })
    void conLetrasEnElDocumentoMuestraMensajeYConservaLosDatos() throws Exception {
        Taller taller = taller("Cerámica", 5);

        MvcResult resultado = mvc.perform(post("/inscripciones")
                .param("tallerId", taller.getId().toString())
                .param("nombre", "Ana Pérez")
                .param("documento", "3011122A"))
                .andExpect(status().isOk())
                .andExpect(view().name("inscribir/formulario"))
                .andReturn();

        String html = cuerpo(resultado);
        assertThat(html).contains("El documento admite solo números, entre 7 y 9 dígitos.");
        assertThat(html).contains("value=\"" + taller.getId() + "\" selected");
        assertThat(html).contains("value=\"Ana Pérez\"");
        assertThat(html).contains("value=\"3011122A\"");
        assertThat(inscripcionRepository.count()).isZero();
    }

    @Test
    @UseCase(id = "UC-002", scenario = "A1: Datos faltantes o inválidos", businessRules = { "BR-008" })
    void conNumerosEnElNombreMuestraMensajeYConservaLosDatos() throws Exception {
        Taller taller = taller("Cerámica", 5);

        MvcResult resultado = mvc.perform(post("/inscripciones")
                .param("tallerId", taller.getId().toString())
                .param("nombre", "Ana Pérez 2")
                .param("documento", "30111222"))
                .andExpect(status().isOk())
                .andExpect(view().name("inscribir/formulario"))
                .andReturn();

        String html = cuerpo(resultado);
        assertThat(html).contains("El nombre admite solo letras, espacios, apóstrofos y guiones.");
        assertThat(html).contains("value=\"" + taller.getId() + "\" selected");
        assertThat(html).contains("value=\"Ana Pérez 2\"");
        assertThat(html).contains("value=\"30111222\"");
        assertThat(inscripcionRepository.count()).isZero();
    }

    @Test
    @UseCase(id = "UC-002", businessRules = { "BR-008" })
    void guardaNormalizadoUnNombreEnMinusculas() throws Exception {
        Taller taller = taller("Cerámica", 5);

        mvc.perform(post("/inscripciones")
                .param("tallerId", taller.getId().toString())
                .param("nombre", "ana pérez")
                .param("documento", "30111222"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/inscripciones/nueva"));

        assertThat(vigentes(taller)).extracting(Inscripcion::getNombre).containsExactly("Ana Pérez");
    }

    @Test
    @UseCase(id = "UC-002", scenario = "A2: Cupo completo", businessRules = { "BR-002" })
    void conCupoCompletoMuestraMensajeYNoInscribe() throws Exception {
        Taller taller = taller("Cerámica", 1);
        inscripcionRepository.save(new Inscripcion(taller, "Ana Pérez", "30111222"));

        MvcResult resultado = mvc.perform(post("/inscripciones")
                .param("tallerId", taller.getId().toString())
                .param("nombre", "Luis Gómez")
                .param("documento", "30333444"))
                .andExpect(status().isOk())
                .andExpect(view().name("inscribir/formulario"))
                .andReturn();

        assertThat(cuerpo(resultado)).contains("El taller ya no tiene lugar.");
        List<Inscripcion> inscripciones = vigentes(taller);
        assertThat(inscripciones).hasSize(1);
        assertThat(inscripciones.get(0).getDocumento()).isEqualTo("30111222");
    }

    @Test
    @UseCase(id = "UC-002", scenario = "A3: Documento ya inscripto", businessRules = { "BR-003" })
    void conDocumentoYaInscriptoMuestraMensajeYNoInscribe() throws Exception {
        Taller taller = taller("Cerámica", 5);
        inscripcionRepository.save(new Inscripcion(taller, "Ana Pérez", "30111222"));

        MvcResult resultado = mvc.perform(post("/inscripciones")
                .param("tallerId", taller.getId().toString())
                .param("nombre", "Otra Persona")
                .param("documento", "30111222"))
                .andExpect(status().isOk())
                .andExpect(view().name("inscribir/formulario"))
                .andReturn();

        assertThat(cuerpo(resultado)).contains("La persona ya está inscripta en el taller.");
        List<Inscripcion> inscripciones = vigentes(taller);
        assertThat(inscripciones).hasSize(1);
        assertThat(inscripciones.get(0).getNombre()).isEqualTo("Ana Pérez");
    }

    @Test
    @UseCase(id = "UC-002", scenario = "A4: El taller cambió durante la confirmación")
    void siElTallerCambioMuestraMensajeYNoInscribe() throws Exception {
        Taller taller = taller("Cerámica", 5);
        // ADR-009: el fallo de versión sale del bean transaccional; la fachada lo traduce.
        doThrow(new ObjectOptimisticLockingFailureException(Taller.class, taller.getId()))
                .when(inscripcionTransaccional).inscribir(any(), any(), any());

        MvcResult resultado = mvc.perform(post("/inscripciones")
                .param("tallerId", taller.getId().toString())
                .param("nombre", "Ana Pérez")
                .param("documento", "30111222"))
                .andExpect(status().isOk())
                .andExpect(view().name("inscribir/formulario"))
                .andReturn();

        String html = cuerpo(resultado);
        assertThat(html).contains("El taller cambió y la inscripción no quedó hecha.");
        assertThat(html).contains("value=\"Ana Pérez\"");
        assertThat(inscripcionRepository.count()).isZero();
    }

    @Test
    @UseCase(id = "UC-002", scenario = "A5: El bedel abandona la inscripción")
    void abandonarNoGuardaNadaYElFormularioVuelveVacio() throws Exception {
        taller("Cerámica", 5);

        // El bedel abre el formulario, no confirma y vuelve a abrirlo.
        mvc.perform(get("/inscripciones/nueva")).andExpect(status().isOk());
        MvcResult resultado = mvc.perform(get("/inscripciones/nueva"))
                .andExpect(status().isOk())
                .andExpect(view().name("inscribir/formulario"))
                .andReturn();

        String html = cuerpo(resultado);
        assertThat(html).contains("Cerámica");
        assertThat(html).doesNotContain("alert-danger");
        assertThat(html).doesNotContain("alert-success");
        assertThat(inscripcionRepository.count()).isZero();
    }
}
