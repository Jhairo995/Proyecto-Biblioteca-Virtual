package com.example.ejemplodemo.dto.suscripcion;

import com.example.ejemplodemo.dto.estadisticas.Periodo;
import com.example.ejemplodemo.dto.estadisticas.Tendencia;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Estado de los planes y movimiento de suscripciones en un periodo. Los administradores no cuentan:
 * no tienen plan. Las tendencias son nulas en el histórico (no hay periodo anterior con qué comparar).
 *
 * @param premium  cuentas con Premium vigente hoy
 * @param conPlan  cuentas que pueden tener plan (lectores y escritores)
 * @param ingresos suma de lo pagado en el checkout durante el periodo (montos simulados)
 */
public record ResumenSuscripciones(Periodo periodo,
                                   long premium,
                                   long conPlan,
                                   List<PlanPorAcceso> porAcceso,
                                   long pagadas,
                                   Tendencia tendenciaPagadas,
                                   long regalos,
                                   long mesesRegalados,
                                   BigDecimal ingresos,
                                   Tendencia tendenciaIngresos,
                                   long mesesVendidos) {

    public long gratuitos() {
        return conPlan - premium;
    }

    public int porcentajePremium() {
        return conPlan == 0 ? 0 : (int) Math.round(premium * 100.0 / conPlan);
    }

    public int porcentajeGratuitos() {
        return conPlan == 0 ? 0 : 100 - porcentajePremium();
    }

    // Monto medio de cada compra del periodo
    public BigDecimal ticketPromedio() {
        return pagadas == 0 ? BigDecimal.ZERO : ingresos.divide(BigDecimal.valueOf(pagadas), 2, RoundingMode.HALF_UP);
    }
}
