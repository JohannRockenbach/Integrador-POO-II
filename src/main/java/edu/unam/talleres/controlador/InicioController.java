package edu.unam.talleres.controlador;

import edu.unam.talleres.servicio.ResumenService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class InicioController {

	private final ResumenService resumenes;

	public InicioController(ResumenService resumenes) {
		this.resumenes = resumenes;
	}

	@GetMapping("/")
	public String principal(Model model) {
		model.addAttribute("resumen", resumenes.resumen());
		return "inicio/principal";
	}

}
