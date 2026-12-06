package com.example.ejemplodemo.controller.escritor;

import com.example.ejemplodemo.Service.EstadisticasService;
import com.example.ejemplodemo.Service.LibroService;
import com.example.ejemplodemo.dto.estadisticas.MetricasLibro;
import com.example.ejemplodemo.dto.estadisticas.Periodo;
import com.example.ejemplodemo.dto.estadisticas.PuestoRanking;
import com.example.ejemplodemo.model.EstadoLibro;
import com.example.ejemplodemo.model.Usuario;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.OptionalLong;

// Estadísticas detalladas del escritor y ranking de escritores
@Controller
@RequestMapping("/escritor")
public class EscritorEstadisticasController {

    private static final int TOP_LIBROS = 10;

    private final EstadisticasService estadisticasService;
    private final LibroService libroService;

    public EscritorEstadisticasController(EstadisticasService estadisticasService, LibroService libroService) {
        this.estadisticasService = estadisticasService;
        this.libroService = libroService;
    }

    @GetMapping("/estadisticas")
    public String estadisticas(@ModelAttribute(name = "usuarioActual", binding = false) Usuario escritor,
                               @RequestParam(required = false) String periodo, Model model) {
        Periodo elegido = Periodo.desdeClave(periodo);
        Long id = escritor.getId();
        List<MetricasLibro> rendimiento = estadisticasService.rendimiento(libroService.librosDeEscritor(escritor), elegido, id);

        model.addAttribute("periodo", elegido);
        model.addAttribute("periodos", Periodo.values());
        model.addAttribute("resumen", estadisticasService.resumen(elegido, id));
        model.addAttribute("serie", estadisticasService.actividad(elegido.getDiasGrafico(), id));
        model.addAttribute("rendimiento", rendimiento);
        model.addAttribute("maxPuntaje", rendimiento.stream().mapToLong(fila -> fila.metricas().puntaje()).max().orElse(0));
        model.addAttribute("categorias", estadisticasService.porCategoria(rendimiento));
        model.addAttribute("accesos", estadisticasService.porAcceso(rendimiento));
        return "escritor/estadisticas";
    }

    @GetMapping("/ranking")
    public String ranking(@ModelAttribute(name = "usuarioActual", binding = false) Usuario escritor,
                          @RequestParam(required = false) String periodo, Model model) {
        Periodo elegido = Periodo.desdeClave(periodo);
        List<PuestoRanking> ranking = estadisticasService.rankingEscritores(elegido);
        PuestoRanking puesto = estadisticasService.puestoDe(ranking, escritor).orElse(null);
        OptionalLong puntos = puesto == null ? OptionalLong.empty() : estadisticasService.puntosParaSubir(ranking, puesto);
        List<MetricasLibro> topLibros = estadisticasService.rendimientoPlataforma(elegido).stream()
                .filter(fila -> fila.libro().getEstado() == EstadoLibro.APROBADO)
                .limit(TOP_LIBROS)
                .toList();

        model.addAttribute("periodo", elegido);
        model.addAttribute("periodos", Periodo.values());
        model.addAttribute("ranking", ranking);
        model.addAttribute("podio", ranking.stream().filter(PuestoRanking::enPodio).limit(3).toList());
        model.addAttribute("puesto", puesto);
        model.addAttribute("puntosParaSubir", puntos.isPresent() ? puntos.getAsLong() : null);
        model.addAttribute("topLibros", topLibros);
        return "escritor/ranking";
    }
}
