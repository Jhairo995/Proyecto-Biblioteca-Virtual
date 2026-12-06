package com.example.ejemplodemo.controller.escritor;

import com.example.ejemplodemo.Service.LibroService;
import com.example.ejemplodemo.model.EstadoLibro;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.security.Principal;

// Datos comunes a todas las pantallas del panel del escritor
@ControllerAdvice(basePackageClasses = EscritorAdvice.class)
public class EscritorAdvice {

    private final LibroService libroService;

    public EscritorAdvice(LibroService libroService) {
        this.libroService = libroService;
    }

    // Contador de libros en revisión que muestra el menú lateral
    @ModelAttribute("revisionMenu")
    public long revisionMenu(Principal principal) {
        return principal == null ? 0 : libroService.contarDeEscritor(principal.getName(), EstadoLibro.PENDIENTE);
    }
}
