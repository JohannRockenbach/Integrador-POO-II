package edu.unam.talleres;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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

/**
 * UC-007: consultar el resumen de talleres, con el reloj fijo (ADR-010).
 * El reloj marca {@link RelojFijo#HOY}; los talleres se dan de alta diez días antes
 * para que la fecha límite pueda quedar en el día de hoy o ya vencida.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(RelojFijo.class)
class UC007ConsultarElResumenDeTalleresTest {

    private static final String SIN_TALLERES = "Todavía no hay talleres cargados.";

    private static final Pattern FILA = Pattern.compile(
            "<tr>\\s*<td>(.*?)</td>\\s*<td>(.*?)</td>\\s*<td>(.*?)</td>\\s*"
                    + "<td><span class=\"[^\"]*\">(.*?)</span></td>\\s*</tr>",
            Pattern.DOTALL);

    @Autowired
    private MockMvc mvc;

    @Autowired
    private TallerRepository tallerRepository;

    @Autowired
    private InscripcionRepository inscripcionRepository;

    @Autowired
    private JdbcTemplate jdbc;

    private record Fila(String taller, String fechaLimite, String cupo, String estado) {
    }

    @BeforeEach
    void limpiar() {
        inscripcionRepository.deleteAll();
        tallerRepository.deleteAll();
    }

    private Taller taller(String nombre, LocalDate fechaLimite, int cupo) {
        LocalDate alta = RelojFijo.HOY.minusDays(10);
        return tallerRepository.save(new Taller(nombre, fechaLimite.plusDays(1), fechaLimite, cupo, alta));
    }

    private Taller taller(String nombre, int diasHastaLaFechaLimite) {
        return taller(nombre, RelojFijo.HOY.plusDays(diasHastaLaFechaLimite), 5);
    }

    private Taller cerradoPorElBedel(Taller taller) {
        taller.cerrar(RelojFijo.HOY.minusDays(5));
        return tallerRepository.save(taller);
    }

    private Inscripcion inscripcionVigente(Taller taller, String nombre, String documento) {
        return inscripcionRepository.save(taller.inscribir(nombre, documento, 0, false));
    }

    private void inscripcionCancelada(Taller taller, String nombre, String documento) {
        Inscripcion inscripcion = inscripcionVigente(taller, nombre, documento);
        inscripcion.cancelar();
        inscripcionRepository.save(inscripcion);
    }

    private String portada() throws Exception {
        return mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(view().name("inicio/principal"))
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
    }

    private static long indicador(String pagina, String nombre) {
        Matcher valor = Pattern.compile(
                "<h2>" + nombre + "</h2>.*?<p class=\"indicador-valor\">(\\d+)</p>", Pattern.DOTALL)
                .matcher(pagina);
        assertThat(valor.find()).as("indicador %s", nombre).isTrue();
        return Long.parseLong(valor.group(1));
    }

    private static List<Fila> filas(String pagina) {
        return FILA.matcher(pagina).results()
                .map(fila -> new Fila(fila.group(1), fila.group(2), fila.group(3), fila.group(4)))
                .toList();
    }

    @Test
    @UseCase(id = "UC-007")
    void muestraLosIndicadoresYLaTablaDeEstadoDeLosTalleres() throws Exception {
        Taller ceramica = taller("Cerámica", 20);
        inscripcionVigente(ceramica, "Ana Pérez", "30111222");

        String pagina = portada();

        assertThat(indicador(pagina, "Talleres abiertos")).isEqualTo(1);
        assertThat(indicador(pagina, "Inscriptos vigentes")).isEqualTo(1);
        assertThat(indicador(pagina, "Próximos cierres")).isZero();
        assertThat(pagina)
                .contains("<h2>Estado de los talleres</h2>")
                .containsSubsequence("<th>Taller</th>", "<th>Fecha límite</th>", "<th>Cupo</th>",
                        "<th>Estado</th>")
                .doesNotContain(SIN_TALLERES);
        assertThat(filas(pagina)).containsExactly(new Fila("Cerámica", "26/12/2026", "1 / 5", "Abierto"));
    }

    @Test
    @UseCase(id = "UC-007", scenario = "A1: No hay talleres cargados", businessRules = { "BR-004" })
    void sinTalleresMuestraLosIndicadoresEnCeroYElMensaje() throws Exception {
        String pagina = portada();

        assertThat(indicador(pagina, "Talleres abiertos")).isZero();
        assertThat(indicador(pagina, "Inscriptos vigentes")).isZero();
        assertThat(indicador(pagina, "Próximos cierres")).isZero();
        assertThat(pagina).contains(SIN_TALLERES).doesNotContain("<table");
    }

    @Test
    @UseCase(id = "UC-007", businessRules = { "BR-001" })
    void laInscripcionAbiertaExigeElTallerAbiertoYLaFechaLimiteSinVencer() throws Exception {
        taller("Vence hoy", 0);
        taller("Vencido ayer", -1);
        cerradoPorElBedel(taller("Cerrado por bedel", 20));

        String pagina = portada();

        assertThat(indicador(pagina, "Talleres abiertos")).isEqualTo(1);
        assertThat(filas(pagina))
                .extracting(Fila::taller, Fila::estado)
                .containsExactlyInAnyOrder(
                        tuple("Vence hoy", "Cierra pronto"),
                        tuple("Vencido ayer", "Cerrado"),
                        tuple("Cerrado por bedel", "Cerrado"));
    }

    @Test
    @UseCase(id = "UC-007", businessRules = { "BR-002" })
    void cierraProntoCuandoFaltanEntreCeroYCincoDias() throws Exception {
        taller("Faltan cero", 0);
        taller("Faltan cinco", 5);
        taller("Faltan seis", 6);

        String pagina = portada();

        assertThat(indicador(pagina, "Próximos cierres")).isEqualTo(2);
        assertThat(filas(pagina))
                .extracting(Fila::taller, Fila::estado)
                .containsExactly(
                        tuple("Faltan cero", "Cierra pronto"),
                        tuple("Faltan cinco", "Cierra pronto"),
                        tuple("Faltan seis", "Abierto"));
    }

    @Test
    @UseCase(id = "UC-007", businessRules = { "BR-003" })
    void cadaTallerMuestraUnUnicoEstado() throws Exception {
        taller("Abierto lejano", 20);
        taller("Por cerrar", 3);
        // Dentro del plazo de 5 días, pero cerrado: no cierra pronto.
        cerradoPorElBedel(taller("Cerrado antes", 3));
        taller("Vencido", -1);

        String pagina = portada();

        assertThat(filas(pagina))
                .extracting(Fila::taller, Fila::estado)
                .containsExactlyInAnyOrder(
                        tuple("Abierto lejano", "Abierto"),
                        tuple("Por cerrar", "Cierra pronto"),
                        tuple("Cerrado antes", "Cerrado"),
                        tuple("Vencido", "Cerrado"));
        assertThat(pagina).contains(
                "<span class=\"estado estado-abierto\">Abierto</span>",
                "<span class=\"estado estado-pronto\">Cierra pronto</span>",
                "<span class=\"estado estado-cerrado\">Cerrado</span>");
    }

    @Test
    @UseCase(id = "UC-007", businessRules = { "BR-004" })
    void losIndicadoresCuentanAbiertosInscriptosVigentesYProximosCierres() throws Exception {
        Taller abierto = taller("Abierto lejano", 20);
        Taller porCerrar = taller("Por cerrar", 3);
        Taller cerrado = taller("Cerrado antes", 20);
        Taller vencido = taller("Vencido", -1);
        inscripcionVigente(abierto, "Ana Pérez", "30111222");
        inscripcionVigente(porCerrar, "Luis Gómez", "30999888");
        inscripcionVigente(cerrado, "Marta Ruiz", "28444555");
        inscripcionVigente(vencido, "Juan Sosa", "33222111");
        inscripcionCancelada(abierto, "Pedro Díaz", "31555666");
        cerradoPorElBedel(cerrado);

        String pagina = portada();

        assertThat(indicador(pagina, "Talleres abiertos")).isEqualTo(2);
        assertThat(indicador(pagina, "Inscriptos vigentes")).isEqualTo(4);
        assertThat(indicador(pagina, "Próximos cierres")).isEqualTo(1);
    }

    @Test
    @UseCase(id = "UC-007", businessRules = { "BR-005" })
    void muestraPrimeroLosAbiertosYCadaGrupoPorFechaLimiteYOrdenDeAlta() throws Exception {
        // Se dan de alta desordenados; los nombres no siguen el orden esperado.
        taller("Vencido ayer", -1);
        taller("Zurcido", 10);
        cerradoPorElBedel(taller("Cerrado lejano", 30));
        taller("Telar", 2);
        taller("Acuarela", 10);
        taller("Vencido antes", -3);
        cerradoPorElBedel(taller("Bordado cerrado", -1));

        assertThat(filas(portada()))
                .extracting(Fila::taller)
                .containsExactly("Telar", "Zurcido", "Acuarela",
                        "Vencido antes", "Vencido ayer", "Bordado cerrado", "Cerrado lejano");
    }

    @Test
    @UseCase(id = "UC-007", businessRules = { "BR-006" })
    void muestraLaFechaLimiteYElCupoConSuFormato() throws Exception {
        Taller ceramica = taller("Cerámica", LocalDate.of(2027, 1, 5), 12);
        inscripcionVigente(ceramica, "Ana Pérez", "30111222");
        inscripcionVigente(ceramica, "Luis Gómez", "30999888");
        inscripcionCancelada(ceramica, "Marta Ruiz", "28444555");
        taller("Telar", LocalDate.of(2027, 2, 9), 100);

        assertThat(filas(portada())).containsExactly(
                new Fila("Cerámica", "05/01/2027", "2 / 12", "Abierto"),
                new Fila("Telar", "09/02/2027", "0 / 100", "Abierto"));
    }

    @Test
    @UseCase(id = "UC-007", businessRules = { "BR-007" })
    void laConsultaNoModificaTalleresNiInscripciones() throws Exception {
        Taller vencido = taller("Vencido", -1);
        Taller porCerrar = taller("Por cerrar", 3);
        inscripcionVigente(vencido, "Ana Pérez", "30111222");
        inscripcionCancelada(porCerrar, "Luis Gómez", "30999888");
        List<Map<String, Object>> talleresAntes = jdbc.queryForList("select * from taller order by id");
        List<Map<String, Object>> inscripcionesAntes = jdbc.queryForList("select * from inscripcion order by id");

        String pagina = portada();

        assertThat(filas(pagina))
                .filteredOn(fila -> fila.taller().equals("Vencido"))
                .extracting(Fila::estado)
                .containsExactly("Cerrado");
        assertThat(jdbc.queryForList("select * from taller order by id")).isEqualTo(talleresAntes);
        assertThat(jdbc.queryForList("select * from inscripcion order by id")).isEqualTo(inscripcionesAntes);
    }
}
