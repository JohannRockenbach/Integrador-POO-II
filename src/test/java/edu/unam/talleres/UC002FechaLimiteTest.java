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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * UC-002 BR-005 y A6: la inscripción abierta, que depende de la fecha límite y del
 * estado del taller (ADR-011), con el reloj fijo (ADR-010).
 * El reloj marca {@link RelojFijo#HOY}; los talleres se dan de alta diez días antes
 * para que la fecha límite pueda quedar en el día de hoy o ya vencida.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(RelojFijo.class)
class UC002FechaLimiteTest {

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

    private Taller tallerConFechaLimite(String nombre, LocalDate fechaLimite) {
        LocalDate alta = RelojFijo.HOY.minusDays(10);
        return tallerRepository.save(new Taller(nombre, RelojFijo.HOY.plusDays(5), fechaLimite, 5, alta));
    }

    private void cerrar(Taller taller) {
        taller.cerrar(RelojFijo.HOY);
        tallerRepository.save(taller);
    }

    private String cuerpo(MvcResult resultado) throws Exception {
        return resultado.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    @UseCase(id = "UC-002", businessRules = { "BR-005" })
    void elListadoSoloOfreceLosTalleresConLaInscripcionAbierta() throws Exception {
        tallerConFechaLimite("Taller Abierto Futuro", RelojFijo.HOY.plusDays(3));
        tallerConFechaLimite("Taller Abierto Hoy", RelojFijo.HOY);
        tallerConFechaLimite("Taller Cerrado Ayer", RelojFijo.HOY.minusDays(1));

        MvcResult resultado = mvc.perform(get("/inscripciones/nueva"))
                .andExpect(status().isOk())
                .andExpect(view().name("inscribir/formulario"))
                .andReturn();

        String html = cuerpo(resultado);
        assertThat(html).contains("Taller Abierto Futuro");
        assertThat(html).contains("Taller Abierto Hoy");
        assertThat(html).doesNotContain("Taller Cerrado Ayer");
    }

    @Test
    @UseCase(id = "UC-002", businessRules = { "BR-005" })
    void seInscribeElMismoDiaDeLaFechaLimite() throws Exception {
        Taller taller = tallerConFechaLimite("Cerámica", RelojFijo.HOY);

        mvc.perform(post("/inscripciones")
                .param("tallerId", taller.getId().toString())
                .param("nombre", "Ana Pérez")
                .param("documento", "30111222"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/inscripciones/nueva"))
                .andExpect(flash().attribute("mensaje", "Participante inscripto."));

        assertThat(inscripcionRepository.findByTallerAndEstadoOrderByIdAsc(taller, EstadoInscripcion.VIGENTE))
                .hasSize(1);
    }

    @Test
    @UseCase(id = "UC-002", scenario = "A6: La inscripción al taller ya cerró", businessRules = { "BR-005" })
    void elDiaSiguienteALaFechaLimiteMuestraMensajeYNoInscribe() throws Exception {
        Taller taller = tallerConFechaLimite("Cerámica", RelojFijo.HOY.minusDays(1));

        MvcResult resultado = mvc.perform(post("/inscripciones")
                .param("tallerId", taller.getId().toString())
                .param("nombre", "Ana Pérez")
                .param("documento", "30111222"))
                .andExpect(status().isOk())
                .andExpect(view().name("inscribir/formulario"))
                .andReturn();

        assertThat(cuerpo(resultado)).contains("La inscripción al taller ya cerró.");
        assertThat(inscripcionRepository.count()).isZero();
    }

    @Test
    @UseCase(id = "UC-002", businessRules = { "BR-005" })
    void elListadoNoOfreceUnTallerCerradoAunqueNoHayaVencidoLaFechaLimite() throws Exception {
        tallerConFechaLimite("Taller Sin Cerrar", RelojFijo.HOY.plusDays(3));
        cerrar(tallerConFechaLimite("Taller Cerrado Antes", RelojFijo.HOY.plusDays(3)));
        cerrar(tallerConFechaLimite("Taller Cerrado En El Limite", RelojFijo.HOY));

        MvcResult resultado = mvc.perform(get("/inscripciones/nueva"))
                .andExpect(status().isOk())
                .andExpect(view().name("inscribir/formulario"))
                .andReturn();

        assertThat(cuerpo(resultado))
                .contains("Taller Sin Cerrar")
                .doesNotContain("Taller Cerrado Antes", "Taller Cerrado En El Limite");
    }

    @Test
    @UseCase(id = "UC-002", scenario = "A6: La inscripción al taller ya cerró", businessRules = { "BR-005" })
    void siElBedelCerroElTallerAlConfirmarMuestraMensajeYNoInscribe() throws Exception {
        Taller taller = tallerConFechaLimite("Cerámica", RelojFijo.HOY.plusDays(3));
        inscripcionRepository.save(new Inscripcion(taller, "Luis Gómez", "30333444"));
        cerrar(taller);

        MvcResult resultado = mvc.perform(post("/inscripciones")
                .param("tallerId", taller.getId().toString())
                .param("nombre", "Ana Pérez")
                .param("documento", "30111222"))
                .andExpect(status().isOk())
                .andExpect(view().name("inscribir/formulario"))
                .andReturn();

        assertThat(cuerpo(resultado)).contains("La inscripción al taller ya cerró.");
        // La inscripción previa sigue vigente y no se agrega ninguna.
        assertThat(inscripcionRepository.findByTallerAndEstadoOrderByIdAsc(taller, EstadoInscripcion.VIGENTE))
                .extracting(Inscripcion::getDocumento)
                .containsExactly("30333444");
        assertThat(inscripcionRepository.count()).isEqualTo(1);
    }
}
