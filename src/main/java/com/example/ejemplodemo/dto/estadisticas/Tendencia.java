package com.example.ejemplodemo.dto.estadisticas;

// Comparación de un indicador con el periodo anterior de la misma duración
public record Tendencia(long actual, long anterior) {

    // Variación porcentual; null cuando antes no había nada con qué comparar
    public Integer porcentaje() {
        if (anterior == 0) {
            return actual == 0 ? 0 : null;
        }
        return (int) Math.round((actual - anterior) * 100.0 / anterior);
    }

    public boolean sube() {
        return actual > anterior;
    }

    public boolean baja() {
        return actual < anterior;
    }
}
