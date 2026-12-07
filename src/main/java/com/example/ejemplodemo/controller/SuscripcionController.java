package com.example.ejemplodemo.controller;

import com.example.ejemplodemo.Service.PasarelaPagoSimulada;
import com.example.ejemplodemo.Service.ReglaNegocioException;
import com.example.ejemplodemo.Service.SuscripcionService;
import com.example.ejemplodemo.dto.suscripcion.OpcionPlan;
import com.example.ejemplodemo.dto.suscripcion.PagoForm;
import com.example.ejemplodemo.model.Suscripcion;
import com.example.ejemplodemo.model.Usuario;
import jakarta.validation.Valid;
import org.springframework.beans.BeanWrapperImpl;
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

import java.time.LocalDateTime;
import java.util.List;

/**
 * Planes y suscripción Premium para lectores y escritores: página de planes (pública), checkout con pago simulado,
 * comprobante y "Mi suscripción". Los administradores no tienen plan (SecurityConfig les cierra /suscripcion/**).
 */
@Controller
@RequestMapping("/suscripcion")
public class SuscripcionController {

    // Duraciones que se destacan en la página de planes (en el checkout se puede elegir cualquiera de 1 a 12)
    private static final List<Integer> DURACIONES_DESTACADAS = List.of(1, 3, 6, 12);

    private final SuscripcionService suscripcionService;

    public SuscripcionController(SuscripcionService suscripcionService) {
        this.suscripcionService = suscripcionService;
    }

    @GetMapping
    public String planes(@ModelAttribute(name = "usuarioActual", binding = false) Usuario usuario, Model model) {
        model.addAttribute("duraciones", destacadas(usuario));
        model.addAttribute("precioPremium", SuscripcionService.PRECIO_MENSUAL);
        return "suscripcion";
    }

    @GetMapping("/pagar")
    public String checkout(@RequestParam(required = false) Integer meses,
                           @ModelAttribute(name = "usuarioActual", binding = false) Usuario usuario,
                           Model model) {
        PagoForm form = new PagoForm();
        if (meses != null && meses >= 1 && meses <= SuscripcionService.MESES_MAX_COMPRA) {
            form.setMeses(meses);
        }
        form.setTitular(usuario.getNombre());
        return vistaCheckout(model, usuario, form);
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
                registrar(resultado, e);
            }
        }
        form.olvidarDatosSensibles();
        return vistaCheckout(model, usuario, form);
    }

    @GetMapping("/comprobante/{id}")
    public String comprobante(@PathVariable Long id,
                              @ModelAttribute(name = "usuarioActual", binding = false) Usuario usuario,
                              Model model) {
        model.addAttribute("suscripcion", suscripcionService.comprobante(id, usuario));
        return "suscripcion/comprobante";
    }

    @GetMapping("/mi-plan")
    public String miPlan(@ModelAttribute(name = "usuarioActual", binding = false) Usuario usuario, Model model) {
        model.addAttribute("historial", suscripcionService.historial(usuario));
        model.addAttribute("duraciones", destacadas(usuario));
        return "suscripcion/mi-plan";
    }

    private String vistaCheckout(Model model, Usuario usuario, PagoForm form) {
        List<OpcionPlan> opciones = suscripcionService.opciones(usuario);
        int elegidos = form.getMeses() == null ? 1 : Math.clamp(form.getMeses(), 1, opciones.size());
        model.addAttribute("form", form);
        model.addAttribute("opciones", opciones);
        model.addAttribute("elegida", opciones.get(elegidos - 1));
        model.addAttribute("tarjetaAprobada", PasarelaPagoSimulada.TARJETA_APROBADA);
        model.addAttribute("tarjetaRechazada", PasarelaPagoSimulada.TARJETA_RECHAZADA);
        return "suscripcion/pagar";
    }

    private List<OpcionPlan> destacadas(Usuario usuario) {
        LocalDateTime inicio = suscripcionService.inicioPara(usuario);
        return DURACIONES_DESTACADAS.stream().map(meses -> suscripcionService.opcion(meses, inicio)).toList();
    }

    // Muestra la regla incumplida junto al campo del formulario, o arriba si no corresponde a ninguno
    private static void registrar(BindingResult resultado, ReglaNegocioException error) {
        String campo = error.getCampo();
        Object formulario = resultado.getTarget();
        if (campo != null && formulario != null && new BeanWrapperImpl(formulario).isReadableProperty(campo)) {
            resultado.rejectValue(campo, "regla", error.getMessage());
        } else {
            resultado.reject("regla", error.getMessage());
        }
    }
}
