package com.example.ejemplodemo.Service;

import com.example.ejemplodemo.dto.estadisticas.Consejo;
import com.example.ejemplodemo.dto.estadisticas.PuestoRanking;
import com.example.ejemplodemo.model.EstadoLibro;
import com.example.ejemplodemo.model.Libro;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;

// Sugerencias del panel del escritor según el estado de sus libros, su ranking y sus metas
public final class ConsejosEscritor {

    static final int MAXIMO = 4;

    private ConsejosEscritor() {
    }

    public static List<Consejo> generar(List<Libro> libros, PuestoRanking puesto, OptionalLong puntosParaSubir,
                                        boolean tieneMetas) {
        List<Consejo> consejos = new ArrayList<>();
        long publicados = contar(libros, EstadoLibro.APROBADO);
        long pendientes = contar(libros, EstadoLibro.PENDIENTE);
        long rechazados = contar(libros, EstadoLibro.RECHAZADO);
        long sinDescripcion = libros.stream()
                .filter(libro -> libro.getDescripcion() == null || libro.getDescripcion().isBlank())
                .count();

        if (rechazados > 0) {
            consejos.add(new Consejo("bi-exclamation-triangle", "aviso", rechazados
                    + " libro(s) fueron rechazados. Revisa su contenido y vuelve a enviarlos con los ajustes necesarios."));
        }
        if (pendientes > 0) {
            consejos.add(new Consejo("bi-hourglass-split", "info", pendientes
                    + " libro(s) esperan revisión. Aparecerán en el catálogo en cuanto un administrador los apruebe."));
        }
        if (publicados == 0) {
            consejos.add(new Consejo("bi-rocket-takeoff", "info",
                    "Publica tu primer libro para empezar a sumar visitas y escalar en el ranking."));
        }
        if (puesto != null && puesto.puntaje() > 0) {
            if (puesto.puesto() == 1) {
                consejos.add(new Consejo("bi-trophy-fill", "exito",
                        "¡Eres el escritor #1 del ranking! Sigue publicando para mantener el primer lugar."));
            } else if (puntosParaSubir.isPresent()) {
                consejos.add(new Consejo("bi-trophy", "exito", "Te faltan " + puntosParaSubir.getAsLong()
                        + " puntos para alcanzar al escritor que está por encima de ti en el ranking."));
            }
        }
        if (sinDescripcion > 0) {
            consejos.add(new Consejo("bi-card-text", "info", sinDescripcion
                    + " libro(s) no tienen descripción. Los lectores eligen mejor cuando saben de qué trata el libro."));
        }
        if (!tieneMetas) {
            consejos.add(new Consejo("bi-bullseye", "info",
                    "Define una meta (por ejemplo, 100 visitas antes de fin de mes) para seguir tu progreso."));
        }
        return consejos.size() > MAXIMO ? consejos.subList(0, MAXIMO) : consejos;
    }

    private static long contar(List<Libro> libros, EstadoLibro estado) {
        return libros.stream().filter(libro -> libro.getEstado() == estado).count();
    }
}
