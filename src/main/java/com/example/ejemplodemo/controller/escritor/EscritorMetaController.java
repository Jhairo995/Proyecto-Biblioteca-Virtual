package com.example.ejemplodemo.controller.escritor;

import com.example.ejemplodemo.Service.EstadisticasService;
import com.example.ejemplodemo.Service.LibroService;
import com.example.ejemplodemo.Service.MetaService;
import com.example.ejemplodemo.Service.ReglaNegocioException;
import com.example.ejemplodemo.dto.estadisticas.Logro;
import com.example.ejemplodemo.dto.estadisticas.Metricas;
import com.example.ejemplodemo.dto.estadisticas.Periodo;
import com.example.ejemplodemo.dto.estadisticas.PuestoRanking;
import com.example.ejemplodemo.model.EstadoLibro;
import com.example.ejemplodemo.model.MetaEscritor;
import com.example.ejemplodemo.model.TipoMeta;
import com.example.ejemplodemo.model.Usuario;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// Metas personales y logros del escritor
@Controller
@RequestMapping("/escritor/metas")
public class EscritorMetaController {

    private static final String REDIRECCION = "redirect:/escritor/metas";

    private final MetaService metaService;
    private final EstadisticasService estadisticasService;
    private final LibroService libroService;

    public EscritorMetaController(MetaService metaService, EstadisticasService estadisticasService,
                                  LibroService libroService) {
        this.metaService = metaService;
        this.estadisticasService = estadisticasService;
        this.libroService = libroService;
    }

    @GetMapping
    public String metas(@ModelAttribute(name = "usuarioActual", binding = false) Usuario escritor, Model model) {
        long publicados = libroService.librosDeEscritor(escritor).stream()
                .filter(libro -> libro.getEstado() == EstadoLibro.APROBADO)
                .count();
        Metricas historico = estadisticasService.historico(escritor.getId());
        Map<TipoMeta, Long> valores = MetaService.valores(historico, publicados);
        List<PuestoRanking> ranking = estadisticasService.rankingEscritores(Periodo.HISTORICO);
        PuestoRanking puesto = estadisticasService.puestoDe(ranking, escritor).orElse(null);
        List<Logro> logros = estadisticasService.logros(historico, publicados, puesto);

        model.addAttribute("metas", metaService.progreso(escritor, valores));
        model.addAttribute("valores", valores);
        model.addAttribute("sugerencias", metaService.sugerencias(valores));
        model.addAttribute("tipos", TipoMeta.values());
        model.addAttribute("logros", logros);
        model.addAttribute("logrosDesbloqueados", logros.stream().filter(Logro::desbloqueado).count());
        model.addAttribute("hoy", LocalDate.now());
        return "escritor/metas";
    }

    @PostMapping
    public String crear(@ModelAttribute(name = "usuarioActual", binding = false) Usuario escritor,
                        @RequestParam(required = false) String tipo,
                        @RequestParam(required = false) String objetivo,
                        @RequestParam(required = false) String fechaLimite,
                        RedirectAttributes redirect) {
        try {
            MetaEscritor meta = metaService.crear(escritor, tipoDesde(tipo), numeroDesde(objetivo), fechaDesde(fechaLimite));
            redirect.addFlashAttribute("exito", "Nueva meta: llegar a " + meta.getObjetivo() + " "
                    + meta.getTipo().getUnidad() + ". ¡Tú puedes!");
        } catch (ReglaNegocioException e) {
            redirect.addFlashAttribute("error", e.getMessage());
            redirect.addFlashAttribute("formTipo", tipo);
            redirect.addFlashAttribute("formObjetivo", objetivo);
            redirect.addFlashAttribute("formFecha", fechaLimite);
        }
        return REDIRECCION;
    }

    @PostMapping("/{id}/eliminar")
    public String eliminar(@ModelAttribute(name = "usuarioActual", binding = false) Usuario escritor,
                           @PathVariable Long id, RedirectAttributes redirect) {
        MetaEscritor meta = metaService.eliminar(escritor, id);
        redirect.addFlashAttribute("exito", "Se eliminó la meta de " + meta.getObjetivo() + " "
                + meta.getTipo().getUnidad() + ".");
        return REDIRECCION;
    }

    // Los valores llegan como texto para responder con un mensaje claro en lugar de un error 400
    private static TipoMeta tipoDesde(String tipo) {
        if (tipo == null || tipo.isBlank()) {
            return null;
        }
        try {
            return TipoMeta.valueOf(tipo.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static Long numeroDesde(String numero) {
        if (numero == null || numero.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(numero.trim());
        } catch (NumberFormatException e) {
            throw new ReglaNegocioException("objetivo", "El objetivo debe ser un número entero.");
        }
    }

    private static LocalDate fechaDesde(String fecha) {
        if (fecha == null || fecha.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(fecha.trim());
        } catch (DateTimeParseException e) {
            throw new ReglaNegocioException("fechaLimite", "La fecha límite no es válida.");
        }
    }
}
