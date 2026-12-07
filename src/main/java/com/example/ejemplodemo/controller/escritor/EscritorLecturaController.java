package com.example.ejemplodemo.controller.escritor;

import com.example.ejemplodemo.Service.EstadisticasService;
import com.example.ejemplodemo.Service.LectorService;
import com.example.ejemplodemo.Service.ReglaNegocioException;
import com.example.ejemplodemo.Service.SuscripcionService;
import com.example.ejemplodemo.controller.RutasLectura;
import com.example.ejemplodemo.controller.VistaSuscripcion;
import com.example.ejemplodemo.dto.suscripcion.PagoForm;
import com.example.ejemplodemo.model.Libro;
import com.example.ejemplodemo.model.Suscripcion;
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
 * El escritor también es lector: su biblioteca y su suscripción Premium viven dentro del estudio, con el mismo menú
 * lateral, en lugar de llevarlo al sitio público. Reutiliza los servicios y los fragmentos de las pantallas del lector
 * (fragments/lectura.html); solo cambian el marco y las direcciones (RutasLectura.ESCRITOR).
 * Los archivos PDF se siguen sirviendo desde /lector/libros/{id}/archivo y /descargar, abiertos también a escritores.
 */
@Controller
@RequestMapping("/escritor")
public class EscritorLecturaController {

    private static final String VISTA_PAGAR = "escritor/pagar";

    private final LectorService lectorService;
    private final EstadisticasService estadisticasService;
    private final SuscripcionService suscripcionService;

    public EscritorLecturaController(LectorService lectorService, EstadisticasService estadisticasService,
                                     SuscripcionService suscripcionService) {
        this.lectorService = lectorService;
        this.estadisticasService = estadisticasService;
        this.suscripcionService = suscripcionService;
    }

    @ModelAttribute("rutas")
    public RutasLectura rutas() {
        return RutasLectura.ESCRITOR;
    }

    // ==========================================
    // BIBLIOTECA
    // ==========================================

    @GetMapping("/biblioteca")
    public String biblioteca(@ModelAttribute(name = "usuarioActual", binding = false) Usuario escritor, Model model) {
        model.addAttribute("miLista", lectorService.miLista(escritor));
        model.addAttribute("idsEnLista", lectorService.idsEnLista(escritor));
        model.addAttribute("catalogo", lectorService.catalogo());
        return "escritor/biblioteca";
    }

    @PostMapping("/biblioteca/lista/{id}")
    public String agregar(@ModelAttribute(name = "usuarioActual", binding = false) Usuario escritor,
                          @PathVariable Long id, RedirectAttributes redirect) {
        Libro libro = lectorService.agregarALista(escritor, id);
        redirect.addFlashAttribute("exito", "«" + libro.getTitulo() + "» se agregó a tu lista.");
        return "redirect:/escritor/biblioteca";
    }

    @PostMapping("/biblioteca/lista/{id}/quitar")
    public String quitar(@ModelAttribute(name = "usuarioActual", binding = false) Usuario escritor,
                         @PathVariable Long id, RedirectAttributes redirect) {
        Libro libro = lectorService.quitarDeLista(escritor, id);
        redirect.addFlashAttribute("exito", "«" + libro.getTitulo() + "» se quitó de tu lista.");
        return "redirect:/escritor/biblioteca";
    }

    @GetMapping("/biblioteca/{id}/leer")
    public String leer(@ModelAttribute(name = "usuarioActual", binding = false) Usuario escritor,
                       @PathVariable Long id, Model model, RedirectAttributes redirect) {
        Libro libro = lectorService.libroPublicado(id);
        if (!lectorService.puedeLeer(escritor, libro)) {
            redirect.addFlashAttribute("error", "«" + libro.getTitulo() + "» es un libro Premium. Mejora tu plan para leerlo.");
            return "redirect:/escritor/suscripcion";
        }
        // Cada apertura del visor suma una visita al libro (sin repetir si se recarga en poco tiempo)
        estadisticasService.registrarVista(libro, escritor);
        model.addAttribute("libro", libro);
        model.addAttribute("puedeDescargar", lectorService.puedeDescargar(escritor));
        return "escritor/leer";
    }

    // ==========================================
    // MI SUSCRIPCIÓN
    // ==========================================

    @GetMapping("/suscripcion")
    public String miPlan(@ModelAttribute(name = "usuarioActual", binding = false) Usuario escritor, Model model) {
        model.addAttribute("historial", suscripcionService.historial(escritor));
        model.addAttribute("duraciones", VistaSuscripcion.destacadas(suscripcionService, escritor));
        return "escritor/suscripcion";
    }

    @GetMapping("/suscripcion/pagar")
    public String checkout(@RequestParam(required = false) Integer meses,
                           @ModelAttribute(name = "usuarioActual", binding = false) Usuario escritor,
                           Model model) {
        VistaSuscripcion.checkout(model, suscripcionService, escritor, VistaSuscripcion.formularioInicial(meses, escritor));
        return VISTA_PAGAR;
    }

    @PostMapping("/suscripcion/pagar")
    public String pagar(@Valid @ModelAttribute("form") PagoForm form, BindingResult resultado,
                        @ModelAttribute(name = "usuarioActual", binding = false) Usuario escritor,
                        Model model, RedirectAttributes redirect) {
        if (!resultado.hasErrors()) {
            try {
                Suscripcion suscripcion = suscripcionService.pagar(escritor, form.getMeses(), form.tarjeta());
                redirect.addFlashAttribute("recienPagado", true);
                return "redirect:/escritor/suscripcion/comprobante/" + suscripcion.getId();
            } catch (ReglaNegocioException e) {
                VistaSuscripcion.registrar(resultado, e);
            }
        }
        form.olvidarDatosSensibles();
        VistaSuscripcion.checkout(model, suscripcionService, escritor, form);
        return VISTA_PAGAR;
    }

    @GetMapping("/suscripcion/comprobante/{id}")
    public String comprobante(@PathVariable Long id,
                              @ModelAttribute(name = "usuarioActual", binding = false) Usuario escritor,
                              Model model) {
        model.addAttribute("suscripcion", suscripcionService.comprobante(id, escritor));
        return "escritor/comprobante";
    }
}
