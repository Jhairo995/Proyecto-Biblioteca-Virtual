package com.example.ejemplodemo.dto.estadisticas;

// Métricas sumadas de un grupo de libros (una categoría, o los gratuitos frente a los Premium).
// porcentaje: puntaje del grupo respecto del grupo con más puntaje de la misma lista (para dibujar la barra)
public record RendimientoGrupo(String nombre, String icono, String portada, int libros, Metricas metricas, int porcentaje) {
}
