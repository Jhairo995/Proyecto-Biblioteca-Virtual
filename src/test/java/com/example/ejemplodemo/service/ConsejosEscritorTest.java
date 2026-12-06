package com.example.ejemplodemo.service;

import com.example.ejemplodemo.Service.ConsejosEscritor;
import com.example.ejemplodemo.dto.estadisticas.Consejo;
import com.example.ejemplodemo.dto.estadisticas.Metricas;
import com.example.ejemplodemo.dto.estadisticas.PuestoRanking;
import com.example.ejemplodemo.model.EstadoLibro;
import com.example.ejemplodemo.model.Libro;
import com.example.ejemplodemo.model.Usuario;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.OptionalLong;

import static org.junit.jupiter.api.Assertions.*;

class ConsejosEscritorTest {

    private static Libro libro(EstadoLibro estado, String descripcion) {
        Libro libro = new Libro();
        libro.setEstado(estado);
        libro.setDescripcion(descripcion);
        return libro;
    }

    private static PuestoRanking puesto(int puesto, long vistas) {
        return new PuestoRanking(puesto, new Usuario(), 1, new Metricas(vistas, 0, 0, 0));
    }

    private static boolean contiene(List<Consejo> consejos, String texto) {
        return consejos.stream().anyMatch(consejo -> consejo.texto().contains(texto));
    }

    @Test
    @DisplayName("Un escritor sin libros recibe la invitación a publicar y a definir una meta")
    void escritorNuevo() {
        List<Consejo> consejos = ConsejosEscritor.generar(List.of(), null, OptionalLong.empty(), false);

        assertTrue(contiene(consejos, "Publica tu primer libro"));
        assertTrue(contiene(consejos, "Define una meta"));
        assertEquals(2, consejos.size());
    }

    @Test
    @DisplayName("Avisa de libros rechazados, pendientes y sin descripción")
    void avisosDeLibros() {
        List<Libro> libros = List.of(libro(EstadoLibro.RECHAZADO, "Texto"), libro(EstadoLibro.PENDIENTE, " "),
                libro(EstadoLibro.APROBADO, "Texto"));

        List<Consejo> consejos = ConsejosEscritor.generar(libros, null, OptionalLong.empty(), true);

        assertEquals("aviso", consejos.getFirst().tono());
        assertTrue(contiene(consejos, "1 libro(s) fueron rechazados"));
        assertTrue(contiene(consejos, "1 libro(s) esperan revisión"));
        assertTrue(contiene(consejos, "1 libro(s) no tienen descripción"));
        assertFalse(contiene(consejos, "Publica tu primer libro"));
    }

    @Test
    @DisplayName("Indica cuántos puntos faltan para subir en el ranking, o felicita al primero")
    void consejosDeRanking() {
        List<Libro> publicados = List.of(libro(EstadoLibro.APROBADO, "Texto"));

        assertTrue(contiene(ConsejosEscritor.generar(publicados, puesto(3, 5), OptionalLong.of(7), true),
                "Te faltan 7 puntos"));
        assertTrue(contiene(ConsejosEscritor.generar(publicados, puesto(1, 5), OptionalLong.empty(), true),
                "escritor #1"));
        assertTrue(ConsejosEscritor.generar(publicados, puesto(1, 0), OptionalLong.empty(), true).isEmpty(),
                "Sin puntos no hay consejo de ranking");
    }

    @Test
    @DisplayName("Nunca muestra más de cuatro consejos")
    void maximoCuatro() {
        List<Libro> libros = List.of(libro(EstadoLibro.RECHAZADO, null), libro(EstadoLibro.PENDIENTE, null));

        List<Consejo> consejos = ConsejosEscritor.generar(libros, puesto(2, 3), OptionalLong.of(4), false);

        assertEquals(4, consejos.size());
    }
}
