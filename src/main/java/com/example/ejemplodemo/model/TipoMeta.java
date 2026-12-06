package com.example.ejemplodemo.model;

// Indicador que mide una meta del escritor (siempre sobre el total acumulado de sus libros)
public enum TipoMeta {
    VISITAS("Visitas", "visitas", "bi-eye"),
    DESCARGAS("Descargas", "descargas", "bi-download"),
    GUARDADOS("Guardados en listas", "guardados", "bi-bookmark-heart"),
    LECTORES("Lectores únicos", "lectores", "bi-people"),
    PUBLICADOS("Libros publicados", "libros publicados", "bi-journal-check");

    private final String etiqueta;
    // Unidad en plural para frases como "500 visitas"
    private final String unidad;
    private final String icono;

    TipoMeta(String etiqueta, String unidad, String icono) {
        this.etiqueta = etiqueta;
        this.unidad = unidad;
        this.icono = icono;
    }

    public String getEtiqueta() {
        return etiqueta;
    }

    public String getUnidad() {
        return unidad;
    }

    public String getIcono() {
        return icono;
    }
}
