package com.example.ejemplodemo.dto.estadisticas;

import com.example.ejemplodemo.model.Libro;

// Rendimiento de un libro en un periodo
public record MetricasLibro(Libro libro, Metricas metricas) {
}
