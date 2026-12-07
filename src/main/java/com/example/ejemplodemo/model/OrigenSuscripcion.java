package com.example.ejemplodemo.model;

// Cómo se obtuvo una suscripción Premium
public enum OrigenSuscripcion {
    // El propio usuario la compró en el checkout (pago simulado)
    PAGO("Pago con tarjeta", "bi-credit-card"),
    // Un administrador la regaló desde el panel, sin costo para el usuario
    REGALO("Regalo", "bi-gift");

    private final String etiqueta;
    private final String icono;

    OrigenSuscripcion(String etiqueta, String icono) {
        this.etiqueta = etiqueta;
        this.icono = icono;
    }

    public String getEtiqueta() {
        return etiqueta;
    }

    public String getIcono() {
        return icono;
    }
}
