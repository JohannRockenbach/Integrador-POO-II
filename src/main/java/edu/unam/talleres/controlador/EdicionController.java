package edu.unam.talleres.controlador;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Optional;

import edu.unam.talleres.dto.DatosEdicionTaller;
import edu.unam.talleres.dto.FormularioEdicion;
import edu.unam.talleres.modelo.ConflictoConcurrenciaException;
import edu.unam.talleres.modelo.TallerException;
import edu.unam.talleres.servicio.EdicionService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/talleres/edicion")
public class EdicionController {

    private static final DateTimeFormatter FORMATO_FECHA =
            DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);

    private static final String TALLER_NO_ENCONTRADO = "No se encontró el taller.";

    private static final String TALLER_CAMBIO = "El taller cambió y la edición no quedó hecha.";

    private final EdicionService ediciones;

    public EdicionController(EdicionService ediciones) {
        this.ediciones = ediciones;
    }

    @GetMapping
    public String formulario(@RequestParam(required = false) Long tallerId, Model model) {
        Object mensaje = model.getAttribute("mensaje");
        String mensajeTexto = mensaje == null ? null : mensaje.toString();
        if (tallerId == null) {
            model.addAttribute("formulario", FormularioEdicion.seleccion(ediciones.talleres(), null, mensajeTexto));
            return "editar/formulario";
        }
        // UC-006 A4: si el taller elegido no existe al abrir el formulario, se informa y el caso termina.
        Optional<DatosEdicionTaller> datos = ediciones.datos(tallerId);
        if (datos.isEmpty()) {
            model.addAttribute("formulario",
                    FormularioEdicion.seleccion(ediciones.talleres(), TALLER_NO_ENCONTRADO, null));
            return "editar/formulario";
        }
        DatosEdicionTaller dato = datos.get();
        model.addAttribute("formulario", FormularioEdicion.edicion(ediciones.talleres(),
                tallerId.toString(), Long.toString(dato.version()), dato.nombre(),
                dato.fecha().format(FORMATO_FECHA), dato.fechaLimiteInscripcion().format(FORMATO_FECHA),
                Integer.toString(dato.cupo()), null, mensajeTexto));
        return "editar/formulario";
    }

    @PostMapping
    public String confirmar(@RequestParam String tallerId, @RequestParam String version,
            @RequestParam String nombre, @RequestParam String fecha,
            @RequestParam String fechaLimiteInscripcion, @RequestParam String cupo,
            Model model, RedirectAttributes redirect) {
        try {
            Long id = taller(tallerId);
            ediciones.editar(id, version(version), nombre,
                    fecha(fecha, "La fecha de inicio"),
                    fecha(fechaLimiteInscripcion, "La fecha límite de inscripción"), cupo(cupo));
            redirect.addFlashAttribute("mensaje", "Taller editado.");
            return "redirect:/talleres/edicion?tallerId=" + id;
        } catch (ConflictoConcurrenciaException ex) {
            // UC-006 A3: el taller cambió y la edición no quedó hecha; el caso termina.
            model.addAttribute("formulario",
                    FormularioEdicion.seleccion(ediciones.talleres(), ex.getMessage(), null));
            return "editar/formulario";
        } catch (TallerException ex) {
            // UC-006 A1 y A2: se indica qué dato es inválido sin perder los datos ingresados.
            model.addAttribute("formulario", FormularioEdicion.edicion(ediciones.talleres(),
                    tallerId, version, nombre, fecha, fechaLimiteInscripcion, cupo, ex.getMessage(), null));
            return "editar/formulario";
        }
    }

    private Long taller(String texto) {
        try {
            return Long.valueOf(texto.strip());
        } catch (NumberFormatException | NullPointerException ex) {
            throw new TallerException("El taller elegido no es válido.");
        }
    }

    private long version(String texto) {
        try {
            return Long.parseLong(texto.strip());
        } catch (NumberFormatException ex) {
            throw new ConflictoConcurrenciaException(TALLER_CAMBIO);
        }
    }

    private LocalDate fecha(String texto, String dato) {
        try {
            return LocalDate.parse(texto.strip(), FORMATO_FECHA);
        } catch (DateTimeParseException ex) {
            throw new TallerException(dato + " se carga con formato dd/mm/aaaa.");
        }
    }

    private int cupo(String texto) {
        try {
            return Integer.parseInt(texto.strip());
        } catch (NumberFormatException ex) {
            throw new TallerException("El cupo debe ser un número entero mayor que cero y menor o igual a cien.");
        }
    }
}
