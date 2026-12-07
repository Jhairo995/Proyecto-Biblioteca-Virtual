package com.example.ejemplodemo.dto.suscripcion;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Precio de contratar Premium por cierta cantidad de meses.
 *
 * @param precioLista   precio mensual sin descuento
 * @param precioMensual precio mensual con el descuento por duración
 * @param inicio        cuándo empezaría (ahora, o al terminar el Premium vigente si se extiende)
 */
public record OpcionPlan(int meses, int descuento, BigDecimal precioLista, BigDecimal precioMensual,
                         BigDecimal total, LocalDateTime inicio, LocalDateTime fin) {

    // Diferencia frente a pagar mes a mes al precio de lista
    public BigDecimal ahorro() {
        return precioLista.multiply(BigDecimal.valueOf(meses)).subtract(total);
    }

    public boolean conDescuento() {
        return descuento > 0;
    }
}
