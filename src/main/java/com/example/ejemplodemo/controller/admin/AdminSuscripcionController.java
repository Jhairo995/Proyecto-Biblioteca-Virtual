package com.example.ejemplodemo.controller.admin;

import com.example.ejemplodemo.Service.SuscripcionService;
import com.example.ejemplodemo.dto.estadisticas.Periodo;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

// Estadísticas de planes: usuarios Premium frente a gratuitos, compras, regalos e ingresos (simulados)
@Controller
@RequestMapping("/admin/suscripciones")
public class AdminSuscripcionController {

    private final SuscripcionService suscripcionService;

    public AdminSuscripcionController(SuscripcionService suscripcionService) {
        this.suscripcionService = suscripcionService;
    }

    @GetMapping
    public String suscripciones(@RequestParam(required = false) String periodo, Model model) {
        Periodo elegido = Periodo.desdeClave(periodo);
        model.addAttribute("periodo", elegido);
        model.addAttribute("periodos", Periodo.values());
        model.addAttribute("resumen", suscripcionService.resumen(elegido));
        model.addAttribute("serie", suscripcionService.ingresosPorMes());
        model.addAttribute("ultimas", suscripcionService.ultimas());
        model.addAttribute("porVencer", suscripcionService.porVencer());
        model.addAttribute("precioPremium", SuscripcionService.PRECIO_MENSUAL);
        return "admin/suscripciones";
    }
}
