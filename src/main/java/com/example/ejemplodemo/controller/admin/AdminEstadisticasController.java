package com.example.ejemplodemo.controller.admin;

import com.example.ejemplodemo.Service.EstadisticasService;
import com.example.ejemplodemo.dto.estadisticas.MetricasLibro;
import com.example.ejemplodemo.dto.estadisticas.Periodo;
import com.example.ejemplodemo.dto.estadisticas.PuestoRanking;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

// Estadísticas de toda la plataforma: libros más populares, ranking de escritores y actividad diaria
@Controller
@RequestMapping("/admin/estadisticas")
public class AdminEstadisticasController {

    private static final int TOP_LIBROS = 10;
    private static final int TOP_ESCRITORES = 10;

    private final EstadisticasService estadisticasService;

    public AdminEstadisticasController(EstadisticasService estadisticasService) {
        this.estadisticasService = estadisticasService;
    }

    @GetMapping
    public String estadisticas(@RequestParam(required = false) String periodo, Model model) {
        Periodo elegido = Periodo.desdeClave(periodo);
        List<MetricasLibro> libros = estadisticasService.rendimientoPlataforma(elegido);
        List<PuestoRanking> ranking = estadisticasService.rankingEscritores(elegido);

        model.addAttribute("periodo", elegido);
        model.addAttribute("periodos", Periodo.values());
        model.addAttribute("resumen", estadisticasService.resumen(elegido, null));
        model.addAttribute("serie", estadisticasService.actividad(elegido.getDiasGrafico(), null));
        model.addAttribute("topLibros", libros.stream().limit(TOP_LIBROS).toList());
        model.addAttribute("librosConActividad", libros.size());
        model.addAttribute("maxPuntaje", libros.isEmpty() ? 0 : libros.getFirst().metricas().puntaje());
        model.addAttribute("ranking", ranking.stream().limit(TOP_ESCRITORES).toList());
        model.addAttribute("totalEscritores", ranking.size());
        model.addAttribute("categorias", estadisticasService.porCategoria(libros));
        model.addAttribute("accesos", estadisticasService.porAcceso(libros));
        return "admin/estadisticas";
    }
}
