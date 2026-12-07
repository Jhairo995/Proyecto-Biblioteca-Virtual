package com.example.ejemplodemo.controller;

import com.example.ejemplodemo.Service.ReglaNegocioException;
import com.example.ejemplodemo.Service.SuscripcionService;
import com.example.ejemplodemo.dto.suscripcion.PagoForm;
import com.example.ejemplodemo.model.Suscripcion;
import com.example.ejemplodemo.model.TipoAcceso;
import com.example.ejemplodemo.model.Usuario;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Planes y suscripción Premium para lectores y escritores: página de planes (pública), checkout con pago simulado,
 * comprobante y "Mi suscripción". Los administradores no tienen plan (SecurityConfig les cierra /suscripcion/**).
 * Los escritores gestionan su plan dentro de su estudio (EscritorLecturaController): sus pantallas se redirigen allí.
 */
@Controller
@RequestMapping("/suscripcion")
public class SuscripcionController {

    private final SuscripcionService suscripcionService;

    public SuscripcionController(SuscripcionService suscripcionService) {
        this.suscripcionService = suscripcionService;
    }

    @ModelAttribute("rutas")
    public RutasLectura rutas() {
        return RutasLectura.LECTOR;
    }

    @GetMapping
    public String planes(@ModelAttribute(name = "usuarioActual", binding = false) Usuario usuario, Model model) {
        model.addAttribute("duraciones", VistaSuscripcion.destacadas(suscripcionService, usuario));
        model.addAttribute("precioPremium", SuscripcionService.PRECIO_MENSUAL);
        return "suscripcion";
    }

    @GetMapping("/pagar")
    public String checkout(@RequestParam(required = false) Integer meses,
                           @ModelAttribute(name = "usuarioActual", binding = false) Usuario usuario,
                           Model model) {
        if (esEscritor(usuario)) {
            return meses == null ? "redirect:/escritor/suscripcion/pagar" : "redirect:/escritor/suscripcion/pagar?meses=" + meses;
        }
        VistaSuscripcion.checkout(model, suscripcionService, usuario, VistaSuscripcion.formularioInicial(meses, usuario));
        return "suscripcion/pagar";
    }

    @PostMapping("/pagar")
    public String pagar(@Valid @ModelAttribute("form") PagoForm form, BindingResult resultado,
                        @ModelAttribute(name = "usuarioActual", binding = false) Usuario usuario,
                        Model model, RedirectAttributes redirect) {
        if (!resultado.hasErrors()) {
            try {
                Suscripcion suscripcion = suscripcionService.pagar(usuario, form.getMeses(), form.tarjeta());
                redirect.addFlashAttribute("recienPagado", true);
                return "redirect:/suscripcion/comprobante/" + suscripcion.getId();
            } catch (ReglaNegocioException e) {
                VistaSuscripcion.registrar(resultado, e);
            }
        }
        form.olvidarDatosSensibles();
        VistaSuscripcion.checkout(model, suscripcionService, usuario, form);
        return "suscripcion/pagar";
    }

    @GetMapping("/comprobante/{id}")
    public String comprobante(@PathVariable Long id,
                              @ModelAttribute(name = "usuarioActual", binding = false) Usuario usuario,
                              Model model) {
        if (esEscritor(usuario)) {
            return "redirect:/escritor/suscripcion/comprobante/" + id;
        }
        model.addAttribute("suscripcion", suscripcionService.comprobante(id, usuario));
        return "suscripcion/comprobante";
    }

    @GetMapping("/mi-plan")
    public String miPlan(@ModelAttribute(name = "usuarioActual", binding = false) Usuario usuario, Model model) {
        if (esEscritor(usuario)) {
            return "redirect:/escritor/suscripcion";
        }
        model.addAttribute("historial", suscripcionService.historial(usuario));
        model.addAttribute("duraciones", VistaSuscripcion.destacadas(suscripcionService, usuario));
        return "suscripcion/mi-plan";
    }

    private static boolean esEscritor(Usuario usuario) {
        return usuario != null && usuario.getAcceso() == TipoAcceso.ESCRITOR;
    }
}
