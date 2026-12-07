package com.example.ejemplodemo.controller;

import com.example.ejemplodemo.Service.EstadisticasService;
import com.example.ejemplodemo.Service.LectorService;
import com.example.ejemplodemo.Service.LibroService;
import com.example.ejemplodemo.model.Libro;
import com.example.ejemplodemo.model.TipoAcceso;
import com.example.ejemplodemo.model.Usuario;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/lector")
public class LectorController {

    private final LectorService lectorService;
    private final LibroService libroService;
    private final EstadisticasService estadisticasService;

    public LectorController(LectorService lectorService, LibroService libroService,
                            EstadisticasService estadisticasService) {
        this.lectorService = lectorService;
        this.libroService = libroService;
        this.estadisticasService = estadisticasService;
    }

    @ModelAttribute("rutas")
    public RutasLectura rutas() {
        return RutasLectura.LECTOR;
    }

    // Los escritores leen dentro de su estudio (EscritorLecturaController), sin salir de su panel
    @GetMapping
    public String panel(@ModelAttribute(name = "usuarioActual", binding = false) Usuario lector, Model model) {
        if (lector.getAcceso() == TipoAcceso.ESCRITOR) {
            return "redirect:/escritor/biblioteca";
        }
        model.addAttribute("miLista", lectorService.miLista(lector));
        model.addAttribute("idsEnLista", lectorService.idsEnLista(lector));
        model.addAttribute("catalogo", lectorService.catalogo());
        return "lector";
    }

    @PostMapping("/lista/{id}")
    public String agregar(@ModelAttribute(name = "usuarioActual", binding = false) Usuario lector,
                          @PathVariable Long id, RedirectAttributes redirect) {
        Libro libro = lectorService.agregarALista(lector, id);
        redirect.addFlashAttribute("exito", "«" + libro.getTitulo() + "» se agregó a tu lista.");
        return "redirect:/lector";
    }

    @PostMapping("/lista/{id}/quitar")
    public String quitar(@ModelAttribute(name = "usuarioActual", binding = false) Usuario lector,
                         @PathVariable Long id, RedirectAttributes redirect) {
        Libro libro = lectorService.quitarDeLista(lector, id);
        redirect.addFlashAttribute("exito", "«" + libro.getTitulo() + "» se quitó de tu lista.");
        return "redirect:/lector";
    }

    @GetMapping("/libros/{id}/leer")
    public String leer(@ModelAttribute(name = "usuarioActual", binding = false) Usuario lector,
                       @PathVariable Long id, Model model, RedirectAttributes redirect) {
        if (lector.getAcceso() == TipoAcceso.ESCRITOR) {
            return "redirect:/escritor/biblioteca/" + id + "/leer";
        }
        Libro libro = lectorService.libroPublicado(id);
        if (!lectorService.puedeLeer(lector, libro)) {
            redirect.addFlashAttribute("error", "«" + libro.getTitulo() + "» es un libro Premium. Mejora tu plan para leerlo.");
            return "redirect:/suscripcion";
        }
        // Cada apertura del visor suma una visita al libro (sin repetir si el lector recarga en poco tiempo)
        estadisticasService.registrarVista(libro, lector);
        model.addAttribute("libro", libro);
        model.addAttribute("puedeDescargar", lectorService.puedeDescargar(lector));
        return "leer";
    }

    // Descarga offline: beneficio exclusivo del plan Premium (ver planes de suscripción)
    @GetMapping("/libros/{id}/descargar")
    public Object descargar(@ModelAttribute(name = "usuarioActual", binding = false) Usuario lector,
                            @PathVariable Long id, RedirectAttributes redirect) {
        Libro libro = lectorService.libroPublicado(id);
        if (!lectorService.puedeDescargar(lector)) {
            redirect.addFlashAttribute("error", "Las descargas offline son exclusivas del plan Premium.");
            return "redirect:/suscripcion";
        }
        estadisticasService.registrarDescarga(libro, lector);
        return ArchivoPdf.adjunto(libroService.archivoDe(libro), libro.getId(), libro.getTitulo());
    }

    @GetMapping("/libros/{id}/archivo")
    public ResponseEntity<Resource> archivo(@ModelAttribute(name = "usuarioActual", binding = false) Usuario lector,
                                            @PathVariable Long id) {
        Libro libro = lectorService.libroPublicado(id);
        if (!lectorService.puedeLeer(lector, libro)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Libro exclusivo para cuentas Premium.");
        }
        return ArchivoPdf.enLinea(libroService.archivoDe(libro), libro.getId());
    }
}
