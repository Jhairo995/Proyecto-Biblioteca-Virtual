package com.example.ejemplodemo.controller;

import com.example.ejemplodemo.Service.PasarelaPagoSimulada;
import com.example.ejemplodemo.Service.ReglaNegocioException;
import com.example.ejemplodemo.Service.SuscripcionService;
import com.example.ejemplodemo.dto.suscripcion.OpcionPlan;
import com.example.ejemplodemo.dto.suscripcion.PagoForm;
import com.example.ejemplodemo.model.Usuario;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Datos de las pantallas de suscripción que comparten el sitio público (SuscripcionController)
 * y el estudio del escritor (EscritorLecturaController): duraciones destacadas, checkout y errores de pago.
 */
public final class VistaSuscripcion {

    // Duraciones que se destacan en planes y "Mi suscripción" (en el checkout se puede elegir cualquiera de 1 a 12)
    private static final List<Integer> DURACIONES_DESTACADAS = List.of(1, 3, 6, 12);

    private VistaSuscripcion() {
    }

    public static List<OpcionPlan> destacadas(SuscripcionService suscripcionService, Usuario usuario) {
        LocalDateTime inicio = suscripcionService.inicioPara(usuario);
        return DURACIONES_DESTACADAS.stream().map(meses -> suscripcionService.opcion(meses, inicio)).toList();
    }

    // Formulario inicial del checkout: los meses pedidos (si son válidos) y el nombre del usuario como titular
    public static PagoForm formularioInicial(Integer meses, Usuario usuario) {
        PagoForm form = new PagoForm();
        if (meses != null && meses >= 1 && meses <= SuscripcionService.MESES_MAX_COMPRA) {
            form.setMeses(meses);
        }
        form.setTitular(usuario.getNombre());
        return form;
    }

    public static void checkout(Model model, SuscripcionService suscripcionService, Usuario usuario, PagoForm form) {
        List<OpcionPlan> opciones = suscripcionService.opciones(usuario);
        int elegidos = form.getMeses() == null ? 1 : Math.clamp(form.getMeses(), 1, opciones.size());
        model.addAttribute("form", form);
        model.addAttribute("opciones", opciones);
        model.addAttribute("elegida", opciones.get(elegidos - 1));
        model.addAttribute("tarjetaAprobada", PasarelaPagoSimulada.TARJETA_APROBADA);
        model.addAttribute("tarjetaRechazada", PasarelaPagoSimulada.TARJETA_RECHAZADA);
    }

    // Muestra la regla incumplida junto al campo del formulario, o arriba si no corresponde a ninguno
    public static void registrar(BindingResult resultado, ReglaNegocioException error) {
        String campo = error.getCampo();
        Object formulario = resultado.getTarget();
        if (campo != null && formulario != null && new BeanWrapperImpl(formulario).isReadableProperty(campo)) {
            resultado.rejectValue(campo, "regla", error.getMessage());
        } else {
            resultado.reject("regla", error.getMessage());
        }
    }
}
