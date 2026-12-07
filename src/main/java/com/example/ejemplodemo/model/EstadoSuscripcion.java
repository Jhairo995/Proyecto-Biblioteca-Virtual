package com.example.ejemplodemo.model;

// Situación de una suscripción en un momento dado (se calcula, no se guarda)
public enum EstadoSuscripcion {
    ACTIVA("Activa"),
    // Comprada mientras otra seguía vigente: empieza cuando termine la anterior
    PROGRAMADA("Programada"),
    VENCIDA("Vencida"),
    CANCELADA("Cancelada");

    private final String etiqueta;

    EstadoSuscripcion(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String getEtiqueta() {
        return etiqueta;
    }

    public String getClase() {
        return name().toLowerCase();
    }
}
