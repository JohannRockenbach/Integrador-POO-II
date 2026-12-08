package edu.unam.talleres.controlador;

import edu.unam.talleres.dto.FormularioCierre;
import edu.unam.talleres.modelo.ConflictoConcurrenciaException;
import edu.unam.talleres.modelo.TallerException;
import edu.unam.talleres.servicio.CierreService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/talleres/cierre")
public class CierreController {

    private final CierreService cierres;

    public CierreController(CierreService cierres) {
        this.cierres = cierres;
    }

    @GetMapping
    public String formulario(Model model) {
        Object mensaje = model.getAttribute("mensaje");
        model.addAttribute("formulario", new FormularioCierre(cierres.talleres(), "", null,
                mensaje == null ? null : mensaje.toString()));
        return "cierre/formulario";
    }

    @PostMapping
    public String confirmar(@RequestParam(required = false) String tallerId,
            Model model, RedirectAttributes redirect) {
        try {
            cierres.cerrar(taller(tallerId));
            redirect.addFlashAttribute("mensaje", "La inscripción del taller quedó cerrada.");
            return "redirect:/talleres/cierre";
        } catch (TallerException | ConflictoConcurrenciaException ex) {
            model.addAttribute("formulario", new FormularioCierre(cierres.talleres(),
                    tallerId == null ? "" : tallerId, ex.getMessage(), null));
            return "cierre/formulario";
        }
    }

    private Long taller(String texto) {
        try {
            return Long.valueOf(texto.strip());
        } catch (NumberFormatException | NullPointerException ex) {
            throw new TallerException("Hay que elegir un taller.");
        }
    }
}
