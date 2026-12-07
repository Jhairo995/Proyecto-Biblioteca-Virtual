package com.example.ejemplodemo.dto.suscripcion;

import java.math.BigDecimal;
import java.util.List;

// Ingresos simulados y compras de cada mes (el último es el mes en curso), para el gráfico de barras
public record SerieIngresos(List<String> etiquetas, List<BigDecimal> montos, List<Long> compras) {

    public boolean vacia() {
        return compras.stream().allMatch(total -> total == 0);
    }
}
