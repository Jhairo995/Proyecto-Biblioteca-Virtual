package com.example.ejemplodemo.model;

// Interacciones de un lector con un libro que alimentan las estadísticas
public enum TipoEvento {
    // El lector abrió el libro en el visor
    VISTA,
    // El lector descargó el PDF (solo cuentas Premium)
    DESCARGA
}
